package com.shadowstick.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Server-owned movement, combat, best-of-three rounds, and match outcome. */
final class AuthoritativeMatch {
    static final int MAX_HEALTH = 200;
    private static final double WORLD_MIN_X = 50;
    private static final double WORLD_MAX_X = 750;
    private static final long INPUT_TIMEOUT_MS = 1500;
    private static final long ROUND_DURATION_MS = 180_000;
    private static final long ROUND_RESULT_MS = 2600;
    private static int lastArenaId = -1;
    private final List<PlayerState> players;
    private String phase = "COUNTDOWN";
    private long countdownUntil;
    private long startedAt;
    private long transitionAt;
    private String winner = "";
    private String roundWinner = "";
    private int round = 1;
    private final int[] roundWins = new int[2];
    private int arenaId;
    private long serverTick;

    AuthoritativeMatch(String first, String firstTag, String second, String secondTag, long now) {
        players = Arrays.asList(new PlayerState(first, 0, safeTag(firstTag)), new PlayerState(second, 1, safeTag(secondTag)));
        arenaId = nextArenaId(-1);
        countdownUntil = now + 3000;
    }

    synchronized boolean acceptInput(String playerId, JsonObject input, long now) {
        PlayerState p = find(playerId);
        if (p == null || !"RUNNING".equals(phase) || p.health <= 0) return false;
        long sequence = integer(input, "sequence", -1);
        if (sequence <= p.lastInputSequence || now - p.lastInputAt < 4) return false;
        p.lastInputSequence = sequence;
        p.lastInputAt = now;
        double axis = Math.max(-1, Math.min(1, number(input, "moveX", 0)));
        p.movementVx = now < p.stunnedUntil ? 0 : axis * 300;
        if (Math.abs(axis) > 0.05) p.facing = axis > 0 ? 1 : -1;
        p.blocking = bool(input, "block");
        p.attacking = bool(input, "attack");
        p.dodging = bool(input, "dodge");
        if (p.dodging && !p.previousDodge) p.dodgeUntil = now + 350;
        p.previousDodge = p.dodging;
        boolean jump = bool(input, "jump");
        if (jump && !p.previousJump && p.grounded) {
            String jumpStyle = input.has("jumpStyle") && input.get("jumpStyle").isJsonPrimitive()
                ? input.get("jumpStyle").getAsString() : "NORMAL";
            switch (jumpStyle) {
                case "HIGH" -> p.vy = 950;
                case "FRONT_FLIP", "BACK_FLIP" -> {
                    p.vy = 630;
                    p.flipDirection = "FRONT_FLIP".equals(jumpStyle) ? 1 : -1;
                    p.flipVx = p.facing * p.flipDirection * 520;
                    p.flipUntil = now + 800;
                    p.flipImpulseUntil = now + 40;
                }
                default -> p.vy = 700;
            }
            p.grounded = false;
        }
        p.previousJump = jump;
        p.attackAngle = Math.max(-45, Math.min(45, number(input, "attackAngle", 0)));
        boolean special = bool(input, "special");
        if (special && !p.previousSpecial && now >= p.specialCooldownUntil) {
            p.specialCharging = true;
            p.specialChargeStartedAt = now;
        }
        if (special && p.specialCharging && now - p.specialChargeStartedAt >= 1500) launchSpecial(p, now);
        if (!special && p.previousSpecial && p.specialCharging) {
            if (now - p.specialChargeStartedAt >= 1500) launchSpecial(p, now);
            else p.specialCharging = false;
        }
        p.previousSpecial = special;
        if (p.specialCharging || p.specialActive) {
            p.movementVx = 0;
            p.attacking = false;
        }
        String weapon = input.has("weapon") ? input.get("weapon").getAsString() : p.weapon;
        if (List.of("STICK", "AK47", "KATANA", "SHOTGUN").contains(weapon)) {
            if (!weapon.equals(p.weapon)) resetWeaponState(p);
            p.weapon = weapon;
        }
        if (now < p.stunnedUntil) p.attacking = false;
        if (p.attacking && !p.previousAttack && now >= p.nextAttackAt) {
            if ("AK47".equals(p.weapon) && p.bulletActive) {
                p.previousAttack = p.attacking;
                return true;
            }
            if ("SHOTGUN".equals(p.weapon) && now < p.shotgunReloadUntil) {
                p.previousAttack = p.attacking;
                return true;
            }
            if ("KATANA".equals(p.weapon)) {
                if (p.attackAngle > 18) p.attackVariant = 2;
                else if (p.attackAngle < -18) p.attackVariant = 3;
                else p.attackVariant = p.katanaCombo++ % 6;
            } else p.attackVariant = 0;
            p.nextAttackAt = now + attackCooldown(p.weapon, p);
            p.attackAnimationUntil = now + attackAnimation(p.weapon, p.attackVariant);
            if ("SHOTGUN".equals(p.weapon) && --p.shotgunAmmo <= 0) {
                p.shotgunAmmo = 3;
                p.shotgunReloadUntil = now + 600;
            }
            if ("AK47".equals(p.weapon)) {
                p.previousBulletX = p.bulletX = p.x + p.facing * 50;
                p.bulletY = p.y + 25;
                p.bulletVx = p.facing * 500;
                p.bulletExpiresAt = now + 800;
                p.bulletActive = true;
            } else resolveAttack(p, other(p), now);
        }
        p.previousAttack = p.attacking;
        return true;
    }

    synchronized void tick(long now, double dt) {
        if ("COUNTDOWN".equals(phase) && now >= countdownUntil) startRound(now);
        if ("ROUND_OVER".equals(phase) && now >= transitionAt) {
            if (roundWins[0] >= 2 || roundWins[1] >= 2 || round >= 3) {
                finish(roundWins[0] == roundWins[1] ? "DRAW" : roundWins[0] > roundWins[1] ? players.get(0).playerId : players.get(1).playerId);
            } else {
                round++;
                arenaId = nextArenaId(arenaId);
                resetRoundPlayers();
                phase = "COUNTDOWN";
                countdownUntil = now + 3000;
                roundWinner = "";
            }
        }
        if (!"RUNNING".equals(phase)) return;
        serverTick++;
        for (PlayerState p : players) {
            if (now >= p.bleedTickAt && now < p.bleedUntil && p.health > 0) {
                p.health = Math.max(0, p.health - 3);
                p.bleedTickAt = now + 1000;
            }
            if (now >= p.bleedUntil) p.bleedTickAt = p.bleedUntil = 0;
            if (now - p.lastInputAt > INPUT_TIMEOUT_MS) {
                p.movementVx = 0;
                p.attacking = false;
                p.blocking = false;
                p.dodging = false;
                p.previousAttack = false;
            }
            if (now < p.stunnedUntil) {
                p.movementVx = 0;
                p.attacking = false;
                p.blocking = false;
            }
            if (p.specialCharging || p.specialActive) {
                p.movementVx = 0;
                p.attacking = false;
            }
            if (now >= p.knockbackUntil) p.knockbackVx = 0;
            p.vx = !p.grounded && now < p.flipImpulseUntil ? p.flipVx : p.movementVx + p.knockbackVx;
            p.x = Math.max(WORLD_MIN_X, Math.min(WORLD_MAX_X, p.x + p.vx * dt));
            p.y += p.vy * dt;
            p.vy -= 980 * dt;
            if (p.y <= 0) { p.y = 0; p.vy = 0; p.grounded = true; p.flipUntil = 0; }
            p.dodging = now < p.dodgeUntil;
        }
        for (PlayerState attacker : players) advanceBullet(attacker, other(attacker), now, dt);
        for (PlayerState attacker : players) advanceSpecial(attacker, other(attacker), now, dt);
        if (players.get(0).health <= 0 || players.get(1).health <= 0) {
            if (players.get(0).health == players.get(1).health) endRound("DRAW", now);
            else endRound(players.get(0).health <= 0 ? players.get(1).playerId : players.get(0).playerId, now);
        } else if (now - startedAt >= ROUND_DURATION_MS) {
            int health0 = players.get(0).health, health1 = players.get(1).health;
            endRound(health0 == health1 ? "DRAW" : health0 > health1 ? players.get(0).playerId : players.get(1).playerId, now);
        }
    }

    private void startRound(long now) {
        phase = "RUNNING";
        startedAt = now;
        players.forEach(p -> { p.lastAttackAt = now - attackCooldown(p.weapon, p); });
    }

    void endRound(String roundWinnerId, long now) {
        if (!"RUNNING".equals(phase)) return;
        roundWinner = roundWinnerId;
        if (!"DRAW".equals(roundWinnerId)) {
            PlayerState winnerPlayer = find(roundWinnerId);
            if (winnerPlayer != null) roundWins[winnerPlayer.slot]++;
        }
        phase = "ROUND_OVER";
        transitionAt = now + ROUND_RESULT_MS;
        for (PlayerState p : players) {
            p.movementVx = p.knockbackVx = p.vx = p.vy = 0;
            p.blocking = p.dodging = p.attacking = false;
        }
    }

    private void resetRoundPlayers() {
        for (PlayerState p : players) {
            p.x = p.slot == 0 ? 200 : 600;
            p.y = p.vx = p.vy = p.movementVx = p.knockbackVx = p.flipVx = 0;
            p.health = MAX_HEALTH;
            p.grounded = true;
            p.attacking = p.blocking = p.dodging = false;
            p.combo = 0;
            p.attackVariant = 0;
            p.bulletActive = false;
            p.specialCharging = p.specialActive = p.previousSpecial = false;
            p.specialChargeStartedAt = p.specialCooldownUntil = p.specialExpiresAt = 0;
            p.attackAnimationUntil = p.knockbackUntil = p.dodgeUntil = p.flipUntil = p.flipImpulseUntil = 0;
            p.flipDirection = 1;
            p.nextAttackAt = 0;
            p.stunnedUntil = p.bleedUntil = p.bleedTickAt = 0;
            p.previousAttack = p.previousJump = p.previousDodge = false;
            p.facing = p.slot == 0 ? 1 : -1;
            resetWeaponState(p);
        }
    }

    private static void resetWeaponState(PlayerState p) {
        p.bulletActive = false;
        p.shotgunAmmo = 3;
        p.shotgunReloadUntil = 0;
        p.katanaCombo = 0;
    }

    private void resolveAttack(PlayerState attacker, PlayerState target, long now) {
        if (target == null || target.health <= 0 || now < target.dodgeUntil || target.specialCharging || target.specialActive) return;
        int directionToTarget = target.x >= attacker.x ? 1 : -1;
        if (attacker.facing != directionToTarget) return;
        double distance = Math.abs(attacker.x - target.x);
        int range = switch (attacker.weapon) { case "SHOTGUN" -> 150; case "KATANA" -> 96; default -> 60; };
        if (distance >= range) return;
        if ("SHOTGUN".equals(attacker.weapon)) {
            double targetHeight = target.y + 15;
            double attackHeight = attacker.y + 5 + Math.tan(Math.toRadians(attacker.attackAngle)) * distance;
            if (Math.abs(targetHeight - attackHeight) >= 35) return;
        } else {
            double attackHeight = attacker.y - 5 + attacker.attackAngle * 0.2;
            if (attackHeight > target.y + 50 || attackHeight + 30 < target.y - 10) return;
        }
        int damage = switch (attacker.weapon) {
            case "AK47" -> 25;
            case "SHOTGUN" -> {
                double hitChance = 0.8 * (1.0 - distance / 150.0) + 0.2;
                int pelletsHit = (int)Math.round(6 * hitChance);
                if (distance < 100) pelletsHit = Math.max(1, pelletsHit);
                yield pelletsHit * 12;
            }
            case "KATANA" -> attacker.katanaCombo++ % 3 == 2 ? 20 : 15;
            default -> 8;
        };
        if (target.blocking) damage = Math.max(1, damage / 4);
        target.health = Math.max(0, target.health - damage);
        attacker.combo = Math.min(10, attacker.combo + 1);
        double direction = target.x >= attacker.x ? 1 : -1;
        double knockback = switch (attacker.weapon) { case "AK47" -> 200; case "KATANA" -> 280; case "SHOTGUN" -> 240; default -> 160; };
        target.knockbackVx = direction * knockback;
        target.knockbackUntil = now + 350;
        if ("KATANA".equals(attacker.weapon)) {
            target.vy = Math.max(target.vy, 140);
            target.bleedUntil = now + 3000;
            target.bleedTickAt = now + 1000;
        }
        if ("SHOTGUN".equals(attacker.weapon)) {
            target.vy = Math.max(target.vy, 120);
            target.stunnedUntil = now + 1000;
        }
    }

    private void advanceBullet(PlayerState attacker, PlayerState target, long now, double dt) {
        if (!attacker.bulletActive) return;
        attacker.previousBulletX = attacker.bulletX;
        attacker.bulletX += attacker.bulletVx * dt;
        boolean crossedTarget = target.health > 0 && target.dodgeUntil <= now && !target.specialCharging && !target.specialActive &&
            Math.max(attacker.previousBulletX, attacker.bulletX) >= target.x - 15 &&
            Math.min(attacker.previousBulletX, attacker.bulletX) <= target.x + 15 &&
            attacker.bulletY >= target.y - 10 && attacker.bulletY <= target.y + 40;
        if (crossedTarget) {
            applyDamage(attacker, target, 25, now);
            attacker.bulletActive = false;
        } else if (now >= attacker.bulletExpiresAt || attacker.bulletX < WORLD_MIN_X || attacker.bulletX > WORLD_MAX_X) {
            attacker.bulletActive = false;
        }
    }

    private void applyDamage(PlayerState attacker, PlayerState target, int damage, long now) {
        if (target.blocking) damage = Math.max(1, damage / 4);
        target.health = Math.max(0, target.health - damage);
        attacker.combo = Math.min(10, attacker.combo + 1);
        double direction = target.x >= attacker.x ? 1 : -1;
        target.knockbackVx = direction * 200;
        target.knockbackUntil = now + 350;
    }

    private void launchSpecial(PlayerState p, long now) {
        if (!p.specialCharging || now < p.specialCooldownUntil) return;
        p.specialCharging = false;
        p.specialActive = true;
        p.specialX = p.previousSpecialX = p.x + p.facing * 40;
        p.specialY = p.y + 20;
        p.specialVx = p.facing * 400;
        p.specialExpiresAt = now + 2000;
        p.specialCooldownUntil = now + 10_000;
    }

    private void advanceSpecial(PlayerState attacker, PlayerState target, long now, double dt) {
        if (!attacker.specialActive) return;
        attacker.previousSpecialX = attacker.specialX;
        attacker.specialX += attacker.specialVx * dt;
        boolean hit = target.health > 0 && !target.specialCharging && !target.specialActive && target.dodgeUntil <= now &&
            Math.max(attacker.previousSpecialX, attacker.specialX) >= target.x - 30 &&
            Math.min(attacker.previousSpecialX, attacker.specialX) <= target.x + 30 &&
            attacker.specialY >= target.y - 10 && attacker.specialY <= target.y + 50;
        if (hit) {
            applyDamage(attacker, target, 100, now);
            attacker.specialActive = false;
        } else if (now >= attacker.specialExpiresAt || attacker.specialX < WORLD_MIN_X || attacker.specialX > WORLD_MAX_X) {
            attacker.specialActive = false;
        }
    }

    private static long attackCooldown(String weapon, PlayerState p) {
        return switch (weapon) { case "AK47" -> 100; case "SHOTGUN" -> 400; case "KATANA" -> p.attackVariant == 5 ? 980 : 620; default -> 250; };
    }
    private static long attackAnimation(String weapon, int variant) {
        return "KATANA".equals(weapon) ? variant == 5 ? 980 : 620 : "SHOTGUN".equals(weapon) ? 400 : 250;
    }
    private void finish(String winnerId) { phase = "FINISHED"; winner = winnerId; roundWinner = winnerId; }
    private PlayerState find(String id) { return players.stream().filter(p -> p.playerId.equals(id)).findFirst().orElse(null); }
    private static String safeTag(String value) { return value != null && value.matches("[A-Za-z0-9_]{3,16}") ? value : "Fighter"; }
    private static synchronized int nextArenaId(int avoid) {
        int next;
        do { next = ThreadLocalRandom.current().nextInt(10); } while (next == lastArenaId || next == avoid);
        lastArenaId = next;
        return next;
    }
    private PlayerState other(PlayerState p) { return players.get(p.slot == 0 ? 1 : 0); }
    synchronized boolean contains(String id) { return find(id) != null; }
    synchronized String phase() { return phase; }
    synchronized String winner() { return winner; }
    synchronized int health(String id) { PlayerState p = find(id); return p == null ? -1 : p.health; }
    synchronized long tickNumber() { return serverTick; }
    synchronized void forfeit(String disconnectedPlayer) {
        if (!"FINISHED".equals(phase) && contains(disconnectedPlayer)) finish(other(find(disconnectedPlayer)).playerId);
    }
    synchronized void setConnected(String playerId, boolean connected) {
        PlayerState player = find(playerId);
        if (player != null) player.connected = connected;
    }
    synchronized JsonObject snapshot(String viewerId, String roomId, String inviteCode, long now) {
        JsonObject message = new JsonObject();
        message.addProperty("type", "state"); message.addProperty("roomId", roomId);
        message.addProperty("inviteCode", inviteCode); message.addProperty("phase", phase);
        message.addProperty("tick", serverTick); message.addProperty("serverTime", now);
        message.addProperty("round", round); message.addProperty("roundWinner", roundWinner);
        message.addProperty("arenaId", arenaId);
        message.addProperty("roundWins0", roundWins[0]); message.addProperty("roundWins1", roundWins[1]);
        message.addProperty("transitionMs", "ROUND_OVER".equals(phase) ? Math.max(0, transitionAt - now) : 0);
        message.addProperty("remainingMs", "RUNNING".equals(phase) ? Math.max(0, ROUND_DURATION_MS - (now - startedAt)) : ROUND_DURATION_MS);
        if ("COUNTDOWN".equals(phase)) message.addProperty("countdownMs", Math.max(0, countdownUntil - now));
        message.addProperty("winner", winner);
        JsonArray list = new JsonArray();
        for (PlayerState p : players) {
            JsonObject state = new JsonObject();
            state.addProperty("playerId", p.playerId); state.addProperty("slot", p.slot);
            state.addProperty("gamerTag", p.gamerTag);
            state.addProperty("x", p.x); state.addProperty("y", p.y);
            state.addProperty("vx", p.vx); state.addProperty("vy", p.vy);
            state.addProperty("health", p.health); state.addProperty("grounded", p.grounded);
            state.addProperty("attacking", now < p.attackAnimationUntil); state.addProperty("blocking", p.blocking);
            state.addProperty("dodging", p.dodging); state.addProperty("weapon", p.weapon);
            state.addProperty("flipping", !p.grounded && now < p.flipUntil);
            state.addProperty("flipDirection", p.flipDirection);
            state.addProperty("stunned", now < p.stunnedUntil); state.addProperty("bleeding", now < p.bleedUntil);
            state.addProperty("attackAngle", p.attackAngle); state.addProperty("attackVariant", p.attackVariant);
            state.addProperty("bulletActive", p.bulletActive);
            state.addProperty("bulletX", p.bulletX); state.addProperty("bulletY", p.bulletY);
            state.addProperty("bulletVx", p.bulletVx);
            state.addProperty("specialCharging", p.specialCharging);
            state.addProperty("specialCharge", p.specialCharging ? Math.min(1, (now - p.specialChargeStartedAt) / 1500.0) : 0);
            state.addProperty("specialActive", p.specialActive);
            state.addProperty("specialX", p.specialX); state.addProperty("specialY", p.specialY);
            state.addProperty("specialVx", p.specialVx);
            state.addProperty("specialCooldownMs", Math.max(0, p.specialCooldownUntil - now));
            state.addProperty("facing", p.facing); state.addProperty("combo", p.combo);
            state.addProperty("roundWins", roundWins[p.slot]); state.addProperty("sequence", p.lastInputSequence);
            state.addProperty("connected", p.connected);
            list.add(state);
        }
        message.add("players", list);
        message.addProperty("viewerPlayerId", viewerId);
        return message;
    }

    private static double number(JsonObject o, String key, double fallback) {
        try { return o.has(key) ? o.get(key).getAsDouble() : fallback; } catch (RuntimeException ex) { return fallback; }
    }
    private static long integer(JsonObject o, String key, long fallback) {
        try { return o.has(key) ? o.get(key).getAsLong() : fallback; } catch (RuntimeException ex) { return fallback; }
    }
    private static boolean bool(JsonObject o, String key) {
        try { return o.has(key) && o.get(key).getAsBoolean(); } catch (RuntimeException ex) { return false; }
    }
}
