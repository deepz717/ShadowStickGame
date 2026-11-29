package com.shadowstick.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class GameHubTest {
    private static final AtomicInteger TEST_TAG = new AtomicInteger();

    private static String connectNamed(GameHub hub, List<String> messages, long now) {
        String id = hub.connect(messages::add, now);
        JsonObject name = msg("set_username");
        name.addProperty("gamerTag", "TestFighter" + TEST_TAG.incrementAndGet());
        hub.message(id, name, now + 1);
        return id;
    }

    @Test void jumpStylesAreServerAuthoritativeAndAppearInSnapshots() {
        AuthoritativeMatch highMatch = new AuthoritativeMatch("a", "FighterA", "b", "FighterB", 0);
        highMatch.tick(3000, 0.033);
        JsonObject highJump = input(1, 0, false); highJump.addProperty("jump", true); highJump.addProperty("jumpStyle", "HIGH");
        assertThat(highMatch.acceptInput("a", highJump, 3001)).isTrue();
        JsonObject highPlayer = highMatch.snapshot("a", "room", "", 3001).getAsJsonArray("players").get(0).getAsJsonObject();
        assertThat(highPlayer.get("vy").getAsDouble()).isEqualTo(950);
        assertThat(highPlayer.get("grounded").getAsBoolean()).isFalse();

        AuthoritativeMatch flipMatch = new AuthoritativeMatch("a", "FighterA", "b", "FighterB", 0);
        flipMatch.tick(3000, 0.033);
        JsonObject backFlip = input(1, -1, false); backFlip.addProperty("jump", true); backFlip.addProperty("jumpStyle", "BACK_FLIP");
        assertThat(flipMatch.acceptInput("a", backFlip, 3001)).isTrue();
        JsonObject flipPlayer = flipMatch.snapshot("a", "room", "", 3001).getAsJsonArray("players").get(0).getAsJsonObject();
        assertThat(flipPlayer.get("flipping").getAsBoolean()).isTrue();
        assertThat(flipPlayer.get("flipDirection").getAsInt()).isEqualTo(-1);
        assertThat(flipPlayer.get("vy").getAsDouble()).isEqualTo(630);
        flipMatch.tick(3034, 0.033);
        flipPlayer = flipMatch.snapshot("a", "room", "", 3034).getAsJsonArray("players").get(0).getAsJsonObject();
        assertThat(flipPlayer.get("vx").getAsDouble()).isEqualTo(520);
    }

    @Test void gamerTagsAreValidatedCaseInsensitiveAndScopedToServerMemory() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 0), second = connectNamed(hub, secondMessages, 2);
        JsonObject invalid = msg("set_username"); invalid.addProperty("gamerTag", "bad tag");
        hub.message(first, invalid, 1);
        assertThat(latest(firstMessages, "error").get("code").getAsString()).isEqualTo("INVALID_GAMER_TAG");
        JsonObject name = msg("set_username"); name.addProperty("gamerTag", "ShadowKing");
        hub.message(first, name, 2);
        assertThat(latest(firstMessages, "username_set").get("scope").getAsString()).isEqualTo("active-server-instance");
        JsonObject duplicate = msg("set_username"); duplicate.addProperty("gamerTag", "shadowking");
        hub.message(second, duplicate, 3);
        assertThat(latest(secondMessages, "error").get("code").getAsString()).isEqualTo("USERNAME_TAKEN");
        JsonObject alternative = msg("set_username"); alternative.addProperty("gamerTag", "NightSlayer"); hub.message(second, alternative, 4);
        JsonObject create = msg("create_room"); hub.message(first, create, 4);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code); hub.message(second, join, 6);
        com.google.gson.JsonArray players = latest(secondMessages, "state").getAsJsonArray("players");
        assertThat(players.get(0).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("ShadowKing");
        assertThat(players.get(1).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("NightSlayer");
        assertThat(latest(firstMessages, "state").get("arenaId").getAsInt())
            .isEqualTo(latest(secondMessages, "state").get("arenaId").getAsInt());
    }

    @Test void explicitLeaveForfeitsForOpponentAndMarksDepartedSlotDisconnected() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 0), second = connectNamed(hub, secondMessages, 2);
        hub.message(first, msg("create_room"), 3);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code); hub.message(second, join, 4);
        MatchRoom room = hub.roomByCode(code);
        room.tick(3004, 3.0);
        hub.message(first, msg("leave"), 3005);
        JsonObject result = latest(secondMessages, "state");
        assertThat(latest(firstMessages, "left")).isNotNull();
        assertThat(result.get("phase").getAsString()).isEqualTo("FINISHED");
        assertThat(result.get("winner").getAsString()).isEqualTo(latest(secondMessages, "connected").get("playerId").getAsString());
        assertThat(result.getAsJsonArray("players").get(0).getAsJsonObject().get("connected").getAsBoolean()).isFalse();
    }
    @Test void privateRoomPairsTwoPlayersAndStartsCountdown() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 1000);
        String second = connectNamed(hub, secondMessages, 1000);
        hub.message(first, msg("create_room"), 1001);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();

        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code.toLowerCase());
        hub.message(second, join, 1002);

        assertThat(hub.roomCount()).isEqualTo(1);
        assertThat(latest(firstMessages, "state").get("phase").getAsString()).isEqualTo("COUNTDOWN");
        assertThat(latest(secondMessages, "state").getAsJsonArray("players")).hasSize(2);
    }

    @Test void quickMatchPairsFourPlayersIntoTwoIndependentRooms() {
        GameHub hub = new GameHub();
        List<String> messages = new ArrayList<>();
        String a = connectNamed(hub, messages, 1), b = connectNamed(hub, messages, 2);
        String c = connectNamed(hub, messages, 3), d = connectNamed(hub, messages, 4);
        hub.message(a, msg("quick_match"), 2);
        hub.message(c, msg("quick_match"), 3);
        hub.message(b, msg("quick_match"), 4);
        hub.message(d, msg("quick_match"), 5);
        assertThat(hub.queuedCount()).isZero();
        assertThat(hub.roomCount()).isEqualTo(2);
        assertThat(hub.roomIds()).hasSize(2);
    }

    @Test void serverSimulatesMovementAndRejectsClientDamageAndOldInputs() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 0), second = connectNamed(hub, secondMessages, 2);
        hub.message(first, msg("create_room"), 1);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code);
        hub.message(second, join, 2);
        MatchRoom room = hub.roomByCode(code);
        room.tick(3002, 3.0);

        JsonObject move = input(1, 0, false); move.addProperty("moveX", 1);
        hub.message(first, move, 3006);
        room.tick(3039, 0.033);
        JsonObject attack = input(2, 0, true); attack.addProperty("weapon", "AK47"); attack.addProperty("damage", 999999);
        hub.message(first, attack, 3043);
        JsonObject stale = input(1, 0, false); stale.addProperty("damage", 999999);
        hub.message(first, stale, 3048);
        room.tick(3072, 0.033);
        for (int i = 0; i < 24; i++) room.tick(3105 + i * 33L, 0.033);
        JsonObject state = room.snapshot(first, 3073);

        assertThat(state.getAsJsonArray("players").get(0).getAsJsonObject().get("x").getAsDouble()).isGreaterThan(200);
        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("health").getAsInt()).isEqualTo(175);
        assertThat(state.getAsJsonArray("players").get(0).getAsJsonObject().get("health").getAsInt()).isEqualTo(200);
    }

    @Test void knockbackSurvivesNeutralInputAndStaleInputTimeout() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 0), second = connectNamed(hub, secondMessages, 2);
        hub.message(first, msg("create_room"), 1);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code);
        hub.message(second, join, 2);
        MatchRoom room = hub.roomByCode(code);
        room.tick(3002, 3.0);

        JsonObject attack = input(1, 0, true); attack.addProperty("weapon", "AK47");
        hub.message(first, attack, 3006);
        JsonObject neutral = input(1, 0, false);
        hub.message(second, neutral, 3012);
        room.tick(3039, 0.033);
        for (int i = 0; i < 24; i++) room.tick(3072 + i * 33L, 0.033);
        JsonObject state = room.snapshot(first, 3700);

        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("health").getAsInt()).isEqualTo(175);
        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("x").getAsDouble()).isGreaterThan(580);
    }

    @Test void firstPlayerWinsTwoRoundsAndMatchEndsAfterTransition() {
        RoundFixture f = new RoundFixture();
        int firstArena = f.match.snapshot(f.first, "room", "", f.now).get("arenaId").getAsInt();
        f.winRound(f.first);
        assertRoundState(f, 1, 1, 0, "ROUND_OVER");
        f.advanceToNextRound();
        JsonObject nextRound = f.match.snapshot(f.first, "room", "", f.now);
        assertThat(nextRound.getAsJsonArray("players").get(0).getAsJsonObject().get("health").getAsInt()).isEqualTo(200);
        assertThat(nextRound.get("arenaId").getAsInt()).isNotEqualTo(firstArena);
        f.winRound(f.first);
        assertRoundState(f, 2, 2, 0, "ROUND_OVER");
        f.now += 2601;
        f.match.tick(f.now, 0.033);
        JsonObject finalState = f.match.snapshot(f.first, "room", "", f.now);
        assertThat(finalState.get("phase").getAsString()).isEqualTo("FINISHED");
        assertThat(finalState.get("winner").getAsString()).isEqualTo(f.first);
        assertThat(finalState.get("round").getAsInt()).isEqualTo(2);
    }

    @Test void secondPlayerCanWinTwoRoundsAndRoundScoreIsPerViewerIdentical() {
        RoundFixture f = new RoundFixture();
        f.winRound(f.second);
        f.advanceToNextRound();
        f.winRound(f.second);
        f.now += 2601;
        f.match.tick(f.now, 0.033);
        JsonObject firstView = f.match.snapshot(f.first, "room", "", f.now);
        JsonObject secondView = f.match.snapshot(f.second, "room", "", f.now);
        assertThat(firstView.get("winner").getAsString()).isEqualTo(f.second);
        assertThat(secondView.get("winner").getAsString()).isEqualTo(f.second);
        assertThat(firstView.get("roundWins0").getAsInt()).isEqualTo(0);
        assertThat(firstView.get("roundWins1").getAsInt()).isEqualTo(2);
    }

    @Test void roundScorePersistsAndHealthResetsForThirdRound() {
        RoundFixture f = new RoundFixture();
        f.winRound(f.first);
        f.advanceToNextRound();
        f.winRound(f.second);
        f.advanceToNextRound();
        JsonObject state = f.match.snapshot(f.first, "room", "", f.now);
        assertThat(state.get("round").getAsInt()).isEqualTo(3);
        assertThat(state.get("roundWins0").getAsInt()).isEqualTo(1);
        assertThat(state.get("roundWins1").getAsInt()).isEqualTo(1);
        assertThat(state.getAsJsonArray("players").get(0).getAsJsonObject().get("health").getAsInt()).isEqualTo(200);
        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("health").getAsInt()).isEqualTo(200);
        assertThat(state.get("phase").getAsString()).isEqualTo("RUNNING");
    }

    @Test void oneRoundEndingIsScoredOnlyOnceAndNoThirdRoundAfterTwoWins() {
        RoundFixture f = new RoundFixture();
        f.winRound(f.first);
        f.match.tick(f.now + 10, 0.033);
        assertThat(f.match.snapshot(f.first, "room", "", f.now + 10).get("roundWins0").getAsInt()).isEqualTo(1);
        f.advanceToNextRound();
        f.winRound(f.first);
        f.now += 2601;
        f.match.tick(f.now, 0.033);
        assertThat(f.match.snapshot(f.first, "room", "", f.now).get("round").getAsInt()).isEqualTo(2);
        assertThat(f.match.phase()).isEqualTo("FINISHED");
    }

    @Test void weaponInputIsAllowListedAndReconnectKeepsRoundState() {
        MatchFixture f = new MatchFixture();
        JsonObject input = input(1, 0, false); input.addProperty("weapon", "CLIENT_DAMAGE_HACK");
        f.hub.message(f.first, input, f.now + 4);
        assertThat(f.room.snapshot(f.first, f.now + 4).getAsJsonArray("players").get(0).getAsJsonObject().get("weapon").getAsString()).isEqualTo("STICK");
        String token = latest(f.firstMessages, "connected").get("resumeToken").getAsString();
        f.hub.disconnect(f.first, f.now + 10);
        List<String> resumedMessages = new ArrayList<>();
        String replacement = f.hub.connect(resumedMessages::add, f.now + 11);
        JsonObject resume = msg("resume"); resume.addProperty("resumeToken", token);
        f.hub.message(replacement, resume, f.now + 12);
        JsonObject resumedState = latest(resumedMessages, "state");
        assertThat(resumedState.get("round").getAsInt()).isEqualTo(1);
        assertThat(resumedState.get("phase").getAsString()).isEqualTo("RUNNING");
    }

    @Test void specialMoveRequiresServerChargeAndDealsServerOwnedDamage() {
        GameHub hub = new GameHub();
        List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        String first = connectNamed(hub, firstMessages, 0), second = connectNamed(hub, secondMessages, 2);
        hub.message(first, msg("create_room"), 1);
        String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
        JsonObject join = msg("join_room"); join.addProperty("inviteCode", code);
        hub.message(second, join, 2);
        MatchRoom room = hub.roomByCode(code);
        room.tick(3002, 0.033);
        JsonObject charge = input(1, 0, false); charge.addProperty("special", true); charge.addProperty("damage", 100000);
        hub.message(first, charge, 3006);
        assertThat(room.snapshot(first, 3007).getAsJsonArray("players").get(0).getAsJsonObject().get("specialCharging").getAsBoolean()).isTrue();
        JsonObject hold = input(2, 0, false); hold.addProperty("special", true); hold.addProperty("damage", 100000);
        hub.message(first, hold, 4506);
        assertThat(room.snapshot(first, 4507).getAsJsonArray("players").get(0).getAsJsonObject().get("specialActive").getAsBoolean()).isTrue();
        for (int i = 0; i < 30; i++) room.tick(4539 + i * 33L, 0.033);
        JsonObject state = room.snapshot(first, 5530);
        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("health").getAsInt()).isEqualTo(100);
        assertThat(state.getAsJsonArray("players").get(0).getAsJsonObject().get("health").getAsInt()).isEqualTo(200);
    }

    @Test void disconnectCanResumeWithinGraceWindow() {
        GameHub hub = new GameHub();
        List<String> oldMessages = new ArrayList<>(), newMessages = new ArrayList<>();
        String first = connectNamed(hub, oldMessages, 10);
        hub.message(first, msg("create_room"), 11);
        String token = latest(oldMessages, "connected").get("resumeToken").getAsString();
        hub.disconnect(first, 100);
        String replacement = hub.connect(newMessages::add, 101);
        JsonObject resume = msg("resume"); resume.addProperty("resumeToken", token);
        hub.message(replacement, resume, 102);
        assertThat(latest(newMessages, "resumed").get("roomId").getAsString()).isNotBlank();
        assertThat(hub.roomCount()).isEqualTo(1);
    }

    @Test void expiredReconnectReservationIsRejectedAndRoomIsReleased() {
        GameHub hub = new GameHub();
        List<String> ownerMessages = new ArrayList<>(), retryMessages = new ArrayList<>();
        String owner = connectNamed(hub, ownerMessages, 1);
        hub.message(owner, msg("create_room"), 2);
        String token = latest(ownerMessages, "connected").get("resumeToken").getAsString();
        hub.disconnect(owner, 10);
        String retry = hub.connect(retryMessages::add, 20_011);
        JsonObject resume = msg("resume"); resume.addProperty("resumeToken", token);
        hub.message(retry, resume, 20_012);
        assertThat(latest(retryMessages, "error").get("code").getAsString()).isEqualTo("RESUME_EXPIRED");
        hub.tick(20_011, 0.033);
        assertThat(hub.roomCount()).isZero();
    }

    private static JsonObject input(int sequence, double move, boolean attack) {
        JsonObject o = msg("input"); o.addProperty("sequence", sequence); o.addProperty("moveX", move); o.addProperty("attack", attack); return o;
    }
    private static JsonObject msg(String type) { JsonObject o = new JsonObject(); o.addProperty("type", type); return o; }
    private static JsonObject latest(List<String> messages, String type) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            JsonObject o = JsonParser.parseString(messages.get(i)).getAsJsonObject();
            if (type.equals(o.get("type").getAsString())) return o;
        }
        throw new AssertionError("No message of type " + type + " in " + messages);
    }

    private static void assertRoundState(RoundFixture f, int round, int firstWins, int secondWins, String phase) {
        JsonObject state = f.match.snapshot(f.first, "room", "", f.now);
        assertThat(state.get("round").getAsInt()).isEqualTo(round);
        assertThat(state.get("roundWins0").getAsInt()).isEqualTo(firstWins);
        assertThat(state.get("roundWins1").getAsInt()).isEqualTo(secondWins);
        assertThat(state.get("phase").getAsString()).isEqualTo(phase);
        assertThat(state.getAsJsonArray("players").get(0).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("TestA");
        assertThat(state.getAsJsonArray("players").get(1).getAsJsonObject().get("gamerTag").getAsString()).isEqualTo("TestB");
    }

    private static final class RoundFixture {
        final String first = "player-a", second = "player-b";
        final AuthoritativeMatch match = new AuthoritativeMatch(first, "TestA", second, "TestB", 0);
        long now = 3000;
        RoundFixture() { match.tick(now, 0.033); }
        void winRound(String playerId) {
            match.endRound(playerId, now);
            assertThat(match.phase()).isEqualTo("ROUND_OVER");
            assertThat(match.snapshot(playerId, "room", "", now).get("roundWinner").getAsString()).isEqualTo(playerId);
        }
        void advanceToNextRound() {
            now += 2601;
            match.tick(now, 0.033);
            now += 3001;
            match.tick(now, 0.033);
            assertThat(match.phase()).isEqualTo("RUNNING");
        }
    }

    private static final class MatchFixture {
        final GameHub hub = new GameHub();
        final List<String> firstMessages = new ArrayList<>(), secondMessages = new ArrayList<>();
        final String first, second, firstPlayerId, secondPlayerId;
        final MatchRoom room;
        long now = 3002;
        int firstSequence;
        int secondSequence;
        MatchFixture() {
            first = connectNamed(hub, firstMessages, 0); second = connectNamed(hub, secondMessages, 2);
            firstPlayerId = latest(firstMessages, "connected").get("playerId").getAsString();
            secondPlayerId = latest(secondMessages, "connected").get("playerId").getAsString();
            hub.message(first, msg("create_room"), 1);
            String code = latest(firstMessages, "room_joined").get("inviteCode").getAsString();
            JsonObject join = msg("join_room"); join.addProperty("inviteCode", code);
            hub.message(second, join, 2);
            room = hub.roomByCode(code);
            room.tick(now, 0.033);
        }
        void winRound(String winner) {
            String attacker = first.equals(winner) ? first : second;
            int sequence = first.equals(attacker) ? firstSequence : secondSequence;
            for (int hit = 0; hit < 8 && room.phase().equals("RUNNING"); hit++) {
                now += 110;
                JsonObject attack = input(++sequence, 0, true); attack.addProperty("weapon", "AK47");
                hub.message(attacker, attack, now);
                now += 5;
                hub.message(attacker, input(++sequence, 0, false), now);
                room.tick(now + 1, 0.033);
                now += 1;
            }
            if (first.equals(attacker)) firstSequence = sequence; else secondSequence = sequence;
            assertThat(room.phase()).isEqualTo("ROUND_OVER");
            String winnerId = first.equals(winner) ? firstPlayerId : secondPlayerId;
            assertThat(room.snapshot(attacker, now).get("roundWinner").getAsString()).isEqualTo(winnerId);
        }
        void advanceToNextRound() {
            now += 2601;
            room.tick(now, 0.033);
            now += 3001;
            room.tick(now, 0.033);
            assertThat(room.phase()).isEqualTo("RUNNING");
        }
    }
}
