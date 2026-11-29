package com.shadowstick.server;

final class PlayerState {
    final String playerId;
    final String gamerTag;
    final int slot;
    double x;
    double y;
    double vx;
    double movementVx;
    double knockbackVx;
    double vy;
    int health = 200;
    boolean connected = true;
    boolean grounded = true;
    boolean attacking;
    boolean blocking;
    boolean dodging;
    String weapon = "STICK";
    int combo;
    long lastInputSequence = -1;
    long lastInputAt;
    long lastAttackAt;
    long nextAttackAt;
    long dodgeUntil;
    long flipUntil;
    long flipImpulseUntil;
    double flipVx;
    int flipDirection = 1;
    long attackAnimationUntil;
    long knockbackUntil;
    long shotgunReloadUntil;
    int shotgunAmmo = 3;
    int katanaCombo;
    double attackAngle;
    int attackVariant;
    long stunnedUntil;
    long bleedUntil;
    long bleedTickAt;
    boolean bulletActive;
    double bulletX;
    double bulletY;
    double bulletVx;
    double previousBulletX;
    long bulletExpiresAt;
    boolean previousSpecial;
    boolean specialCharging;
    boolean specialActive;
    long specialChargeStartedAt;
    long specialCooldownUntil;
    long specialExpiresAt;
    double specialX;
    double specialY;
    double specialVx;
    double previousSpecialX;
    boolean previousAttack;
    boolean previousJump;
    boolean previousDodge;
    int facing = 1;

    PlayerState(String playerId, int slot, String gamerTag) {
        this.playerId = playerId;
        this.gamerTag = gamerTag;
        this.slot = slot;
        this.x = slot == 0 ? 200 : 600;
        this.facing = slot == 0 ? 1 : -1;
    }
}
