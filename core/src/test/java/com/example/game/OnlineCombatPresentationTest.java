package com.example.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.badlogic.gdx.math.Vector2;
import org.junit.Test;

public class OnlineCombatPresentationTest {
    @Test public void stickSwingVisualAdvancesAndAlternatesWithoutApplyingDamage() {
        StickPlayer player = new StickPlayer(new Vector2(100f, 100f), true, 200);
        StickWeapon weapon = (StickWeapon)player.getCurrentWeapon();
        int startingDirection = player.weaponSpinDirection;
        weapon.playVisualAttack();
        float startingTimer = player.attackTimer;
        weapon.updateVisual(0.1f);

        assertTrue(player.isAttacking());
        assertNotEquals(startingDirection, player.weaponSpinDirection);
        assertTrue(player.attackTimer < startingTimer);
        assertEquals(200, player.getHealth());
    }

    @Test public void confirmedRangedAndKatanaAttacksStartTheirExistingCosmeticActionsOnly() {
        StickPlayer player = new StickPlayer(new Vector2(100f, 100f), true, 200);

        AK47Weapon ak47 = new AK47Weapon(player);
        ak47.playVisualAttack();
        float rifleTimer = player.attackTimer;
        ak47.updateVisual(0.05f);
        assertTrue(player.attackTimer < rifleTimer);

        player.isAttacking = false;
        ShotgunWeapon shotgun = new ShotgunWeapon(player);
        shotgun.playVisualAttack();
        float shotgunTimer = player.attackTimer;
        shotgun.updateVisual(0.05f);
        assertTrue(player.isAttacking());
        assertTrue(player.attackTimer < shotgunTimer);

        player.isAttacking = false;
        KatanaWeapon katana = new KatanaWeapon(player);
        katana.playVisualAttack(5);
        assertTrue(player.isAttacking());
        assertEquals(KatanaWeapon.AttackStyle.HEAVY_TWO_STAGE, katana.getAttackStyle());
        assertEquals(200, player.getHealth());
    }
}
