package com.superhero.superserummod.test;

import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.entity.TimePortal;
import com.superhero.superserummod.entity.TimeRemnant;
import com.superhero.superserummod.power.*;
import com.superhero.superserummod.power.behavior.SpeedBehavior;
import com.superhero.superserummod.power.behavior.SuperJumpBehavior;
import com.superhero.superserummod.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(SuperSerumMod.MODID)
@PrefixGameTestTemplate(false)
public final class PowerTests {
  private PowerTests() {}

  @GameTest(template = "empty")
  public static void grantFillsSlotsInOrder(GameTestHelper helper) {
    PlayerPowers powers = new PlayerPowers();
    powers.grant(Power.FLIGHT);
    powers.grant(Power.SUPER_SPEED);
    powers.grant(Power.SUPER_JUMP);
    powers.grant(Power.LASER_EYES); // 4th: owned but no free slot

    helper.assertTrue(
      powers.slot(0).orElse(null) == Power.FLIGHT,
      "Slot 0 should be flight"
    );
    helper.assertTrue(
      powers.slot(1).orElse(null) == Power.SUPER_SPEED,
      "Slot 1 should be speed"
    );
    helper.assertTrue(
      powers.slot(2).orElse(null) == Power.SUPER_JUMP,
      "Slot 2 should be jump"
    );
    helper.assertTrue(
      powers.has(Power.LASER_EYES),
      "4th power should still be owned"
    );
    helper.assertTrue(
      !powers.grant(Power.FLIGHT),
      "Granting twice should do nothing"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  public static void revokeClearsSlotAndActive(GameTestHelper helper) {
    PlayerPowers powers = new PlayerPowers();
    powers.grant(Power.FLIGHT);
    powers.setActive(Power.FLIGHT, true);
    powers.revoke(Power.FLIGHT);

    helper.assertTrue(!powers.has(Power.FLIGHT), "Should not own flight");
    helper.assertTrue(powers.slot(0).isEmpty(), "Slot should be empty");
    helper.assertTrue(!powers.isActive(Power.FLIGHT), "Flight should be off");

    powers.grant(Power.SUPER_SPEED);
    helper.assertTrue(
      powers.slot(0).orElse(null) == Power.SUPER_SPEED,
      "New power should take the freed slot"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  public static void cannotActivateUnownedPower(GameTestHelper helper) {
    PlayerPowers powers = new PlayerPowers();
    powers.setActive(Power.LASER_EYES, true);
    helper.assertTrue(
      !powers.isActive(Power.LASER_EYES),
      "Unowned power switched on"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  public static void savesAndLoads(GameTestHelper helper) {
    PlayerPowers original = new PlayerPowers();
    original.grant(Power.FLIGHT);
    original.grant(Power.SUPER_STRENGTH);
    original.setSlot(2, Power.FLIGHT); // move flight to the last slot
    original.setActive(Power.FLIGHT, true);

    Tag saved = PlayerPowers.CODEC.encodeStart(
      NbtOps.INSTANCE,
      original
    ).getOrThrow();
    PlayerPowers loaded = PlayerPowers.CODEC.parse(
      NbtOps.INSTANCE,
      saved
    ).getOrThrow();

    helper.assertTrue(
      loaded.has(Power.FLIGHT) && loaded.has(Power.SUPER_STRENGTH),
      "Owned powers lost"
    );
    helper.assertTrue(
      loaded.slot(0).isEmpty(),
      "Slot 0 should be empty after the move"
    );
    helper.assertTrue(
      loaded.slot(1).orElse(null) == Power.SUPER_STRENGTH,
      "Slot 1 should be strength"
    );
    helper.assertTrue(
      loaded.slot(2).orElse(null) == Power.FLIGHT,
      "Slot 2 should be flight"
    );
    helper.assertTrue(
      !loaded.isActive(Power.FLIGHT),
      "Active state should not be saved"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void flightAllowsFloatingAndCleansUp(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setGameMode(GameType.SURVIVAL);
    player.getData(ModAttachments.POWERS).grant(Power.FLIGHT);

    PowerActivation.setActive(player, Power.FLIGHT, true);
    helper.assertTrue(player.mayFly(), "Flight should allow floating");

    PowerActivation.setActive(player, Power.FLIGHT, false);
    helper.assertTrue(
      !player.mayFly(),
      "Turning flight off should remove it in survival"
    );
    helper.assertTrue(
      !player.getAbilities().flying,
      "Should not be left in vanilla flight"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void superSpeedLevelsAndCleansUp(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    double baseSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
    double baseStep = player.getAttributeValue(Attributes.STEP_HEIGHT);

    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    helper.assertTrue(
      Math.abs(
          player.getAttributeValue(Attributes.MOVEMENT_SPEED) - baseSpeed * 2
        ) <
        1.0E-6,
      "Level 1 should be 2x speed"
    );
    helper.assertTrue(
      player.getAttributeValue(Attributes.STEP_HEIGHT) >= 1.0,
      "Super Speed should step up full blocks"
    );

    SpeedBehavior.changeLevel(player, 100); // clamps to 10
    helper.assertTrue(
      player.getData(ModAttachments.POWERS).speedLevel() == 10,
      "Level should stop at 10"
    );
    helper.assertTrue(
      Math.abs(
          player.getAttributeValue(Attributes.MOVEMENT_SPEED) - baseSpeed * 20
        ) <
        1.0E-6,
      "Level 10 should be 20x speed"
    );

    PowerActivation.setActive(player, Power.SUPER_SPEED, false);
    helper.assertTrue(
      player.getAttributeValue(Attributes.MOVEMENT_SPEED) == baseSpeed,
      "Speed should go back to normal"
    );
    helper.assertTrue(
      player.getAttributeValue(Attributes.STEP_HEIGHT) == baseStep,
      "Step height should go back to normal"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void speedAbilitiesNeedSpeedAndSwitchOff(
    GameTestHelper helper
  ) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    powers.grant(Power.SUPER_SPEED);
    player.setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5))); // open air inside the test area
    helper.assertTrue(
      !Phasing.isStuck(player),
      "Test player should start in open air"
    );

    SpeedAbilities.use(player, SpeedAbility.PHASING);
    helper.assertTrue(
      !powers.isSpeedAbilityActive(SpeedAbility.PHASING),
      "Abilities should need Super Speed on"
    );

    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    SpeedAbilities.use(player, SpeedAbility.PHASING);
    helper.assertTrue(
      powers.isSpeedAbilityActive(SpeedAbility.PHASING),
      "Phasing should toggle on"
    );
    SpeedAbilities.use(player, SpeedAbility.LIGHTNING);
    helper.assertTrue(
      !powers.isSpeedAbilityActive(SpeedAbility.LIGHTNING),
      "Lightning fires once, it never stays on"
    );

    PowerActivation.setActive(player, Power.SUPER_SPEED, false);
    helper.assertTrue(
      !powers.isSpeedAbilityActive(SpeedAbility.PHASING),
      "Turning off Super Speed should switch abilities off"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void phasingPassesWallsButNotBedrock(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    PlayerPowers powers = player.getData(ModAttachments.POWERS);
    powers.grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);

    BlockPos wall = helper.absolutePos(new BlockPos(1, 2, 1));
    BlockPos bedrock = helper.absolutePos(new BlockPos(2, 2, 1));
    helper.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
    helper.setBlock(new BlockPos(2, 2, 1), Blocks.BEDROCK);
    player.setPos(wall.getX() + 0.5, wall.getY() - 1, wall.getZ() + 0.5); // feet below the wall block

    helper.assertTrue(
      !Phasing.canPhaseThrough(
        player,
        Blocks.STONE.defaultBlockState(),
        helper.getLevel(),
        wall
      ),
      "Shouldn't phase without Phasing on"
    );

    SpeedAbilities.use(player, SpeedAbility.PHASING);
    helper.assertTrue(
      Phasing.canPhaseThrough(
        player,
        Blocks.STONE.defaultBlockState(),
        helper.getLevel(),
        wall
      ),
      "Should phase through stone"
    );
    helper.assertTrue(
      !Phasing.canPhaseThrough(
        player,
        Blocks.BEDROCK.defaultBlockState(),
        helper.getLevel(),
        bedrock
      ),
      "Bedrock should stay solid"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void lightningHitsWhatYouLookAt(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setPos(helper.absoluteVec(new Vec3(0.5, 1, 1.5)));
    player.setYRot(-90f); // look along +X
    player.setYHeadRot(-90f);
    player.setXRot(0f);
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);

    Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1));
    SpeedAbilities.use(player, SpeedAbility.LIGHTNING);

    helper.assertTrue(
      zombie.getHealth() < zombie.getMaxHealth(),
      "Lightning should hit the zombie"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void tornadoLiftsThenFlings(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);

    Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 1, 1)); // 3 blocks away

    SpeedAbilities.use(player, SpeedAbility.TORNADO);
    Tornado.tick(player);
    helper.assertTrue(
      zombie.getDeltaMovement().y > 0,
      "Tornado should lift the zombie"
    );

    SpeedAbilities.use(player, SpeedAbility.TORNADO); // switch off = fling
    helper.assertTrue(
      zombie.getDeltaMovement().x > 0.5,
      "Zombie should be flung away"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void superJumpLaunchesAndLandsSafely(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setGameMode(GameType.SURVIVAL);
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_JUMP);

    PowerActivation.setActive(player, Power.SUPER_JUMP, true);
    helper.assertTrue(
      player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0,
      "Normal jumping should be off while charging"
    );
    PowerActivation.setActive(player, Power.SUPER_JUMP, false);
    helper.assertTrue(
      player.getAttributeValue(Attributes.JUMP_STRENGTH) > 0,
      "Normal jumping should come back after charging"
    );

    player.setOnGround(true);
    PowerBehaviors.get(Power.SUPER_JUMP).onChargeRelease(
      player,
      SuperJumpBehavior.MAX_CHARGE
    );
    helper.assertTrue(
      player.getDeltaMovement().y > 2.9,
      "Full charge should launch hard"
    );
    helper.assertTrue(
      SuperJumpBehavior.isAirborne(player),
      "Should be marked as super jumping"
    );

    float health = player.getHealth();
    player.causeFallDamage(40f, 1f, player.damageSources().fall());
    helper.assertTrue(
      player.getHealth() == health,
      "Super jump landing should not hurt"
    );
    helper.assertTrue(
      !SuperJumpBehavior.isAirborne(player),
      "Landing should end the jump"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void superStrengthHitsHardAndCarriesMobs(
    GameTestHelper helper
  ) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_STRENGTH);
    double baseDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));

    helper.assertTrue(
      !StrengthCarry.tryPickUp(player, zombie),
      "Can't lift mobs while it's off"
    );

    PowerActivation.setActive(player, Power.SUPER_STRENGTH, true);
    helper.assertTrue(
      player.getAttributeValue(Attributes.ATTACK_DAMAGE) > baseDamage + 7,
      "Punches should hit much harder"
    );
    helper.assertTrue(
      StrengthCarry.tryPickUp(player, zombie),
      "Should lift the zombie"
    );
    helper.assertTrue(
      zombie.getVehicle() == player,
      "Zombie should be carried"
    );

    PowerActivation.setActive(player, Power.SUPER_STRENGTH, false);
    helper.assertTrue(
      zombie.getVehicle() == null,
      "Turning it off should drop the mob"
    );
    helper.assertTrue(
      player.getAttributeValue(Attributes.ATTACK_DAMAGE) == baseDamage,
      "Damage should go back to normal"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  public static void carryPoseFitsMobSize(GameTestHelper helper) {
    helper.assertTrue(
      CarryPose.of(helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1))) ==
        CarryPose.ARMS,
      "Pigs are carried in the arms"
    );
    helper.assertTrue(
      CarryPose.of(helper.spawn(EntityType.SHEEP, new BlockPos(1, 1, 1))) ==
        CarryPose.SHOULDERS,
      "Sheep go on the shoulders"
    );
    helper.assertTrue(
      CarryPose.of(helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1))) ==
        CarryPose.OVERHEAD,
      "Zombies get lifted overhead"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void laserEyesBurnAndOverheat(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setPos(helper.absoluteVec(new Vec3(0.5, 1, 1.5)));
    player.setYRot(-90f); // look along +X
    player.setYHeadRot(-90f);
    player.setXRot(0f);
    player.getData(ModAttachments.POWERS).grant(Power.LASER_EYES);
    Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1));

    PowerActivation.setActive(player, Power.LASER_EYES, true);
    PowerActivation.tick(player);
    helper.assertTrue(
      zombie.getHealth() < zombie.getMaxHealth(),
      "The beam should hurt the zombie"
    );
    helper.assertTrue(
      zombie.getRemainingFireTicks() > 0,
      "The beam should set it on fire"
    );

    for (int i = 0; i < 101; i++) {
      LaserEyes.tick(player);
    }
    helper.assertTrue(
      !player.getData(ModAttachments.POWERS).isActive(Power.LASER_EYES),
      "Firing too long should overheat and shut it off"
    );

    PowerActivation.setActive(player, Power.LASER_EYES, true);
    LaserEyes.tick(player);
    helper.assertTrue(
      !player.getData(ModAttachments.POWERS).isActive(Power.LASER_EYES),
      "Can't fire again until it cools down"
    );
    helper.succeed();
  }

  @GameTest(template = "empty")
  @SuppressWarnings("removal")
  public static void rewindGoesBackAndHeals(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.setGameMode(GameType.SURVIVAL);
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);

    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);
    TimeRewind.tick(player); // remembered: here, full health
    player.teleportTo(start.x + 1, start.y, start.z + 1);
    player.setHealth(5f);
    TimeRewind.tick(player);

    SpeedAbilities.use(player, SpeedAbility.REWIND);
    for (int i = 0; i < 20; i++) {
      TimeRewind.tick(player);
    }
    helper.assertTrue(
      player.position().distanceTo(start) < 0.01,
      "Rewind should go back to the start"
    );
    helper.assertTrue(
      player.getHealth() == player.getMaxHealth(),
      "Rewind should heal back"
    );
    helper.succeed();
  }

  @GameTest(template = "empty", timeoutTicks = 60)
  public static void timePortalClosesItself(GameTestHelper helper) {
    TimePortal portal = TimePortal.open(
      helper.getLevel(),
      helper.absoluteVec(new Vec3(1.5, 1, 1.5)),
      0,
      20,
      false
    );
    helper.assertTrue(portal != null && portal.isAlive(), "Portal should open");
    helper.runAfterDelay(25, () -> {
      helper.assertTrue(portal.isRemoved(), "Portal should close by itself");
      helper.succeed();
    });
  }

  @GameTest(template = "empty", timeoutTicks = 150)
  @SuppressWarnings("removal")
  public static void timeRemnantSummonsAndDismisses(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);

    TimeRemnants.summon(player, false);
    TimeRemnant remnant = TimeRemnants.get(player);
    helper.assertTrue(remnant != null, "Time Remnant should appear");
    helper.assertTrue(
      remnant.script() == TimeRemnant.Script.ENTER,
      "It should run in through a portal"
    );

    helper.runAfterDelay(50, () -> {
      helper.assertTrue(
        remnant.script() == TimeRemnant.Script.NONE,
        "The entrance should finish"
      );
      SpeedAbilities.use(player, SpeedAbility.TIME_REMNANT);
      helper.assertTrue(
        remnant.script() == TimeRemnant.Script.EXIT,
        "Using it again should start the exit"
      );
    });
    helper.runAfterDelay(125, () -> {
      helper.assertTrue(remnant.isRemoved(), "It should leave after waving");
      SpeedAbilities.use(player, SpeedAbility.TIME_REMNANT);
      helper.assertTrue(
        TimeRemnants.get(player) == null,
        "It should be on cooldown"
      );
      helper.succeed();
    });
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  @SuppressWarnings("removal")
  public static void timeRemnantFollowsCommands(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);
    SpeedAbilities.use(player, SpeedAbility.TIME_REMNANT);

    helper.runAfterDelay(50, () -> {
      TimeRemnant remnant = TimeRemnants.get(player);
      Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
      TimeRemnants.command(
        player,
        RemnantCommand.ATTACK,
        zombie.getId(),
        BlockPos.ZERO
      );
      helper.assertTrue(
        remnant.getTarget() == zombie,
        "Attack should target the zombie"
      );

      TimeRemnants.command(
        player,
        RemnantCommand.ATTACK,
        player.getId(),
        BlockPos.ZERO
      );
      helper.assertTrue(
        remnant.getTarget() == zombie,
        "It must never be told to attack its owner"
      );

      TimeRemnants.command(player, RemnantCommand.DEFEND, -1, BlockPos.ZERO);
      helper.assertTrue(
        remnant.mode() == TimeRemnant.Mode.DEFEND &&
          remnant.getTarget() == null,
        "Defend resets the target"
      );

      TimeRemnants.command(player, RemnantCommand.DISMISS, -1, BlockPos.ZERO);
      helper.assertTrue(
        remnant.script() == TimeRemnant.Script.EXIT,
        "Dismiss should start the exit"
      );
      helper.succeed();
    });
  }

  @GameTest(template = "empty", timeoutTicks = 120)
  @SuppressWarnings("removal")
  public static void timeRemnantSwitchesPlaces(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);
    SpeedAbilities.use(player, SpeedAbility.TIME_REMNANT);

    helper.runAfterDelay(50, () -> {
      TimeRemnant remnant = TimeRemnants.get(player);
      remnant.moveTo(start.x + 3, start.y, start.z + 3, 0, 0);
      Vec3 remnantSpot = remnant.position();
      TimeRemnants.command(player, RemnantCommand.SWITCH, -1, BlockPos.ZERO);
      helper.assertTrue(
        remnant.script() == TimeRemnant.Script.SWITCH,
        "Switch should start"
      );

      helper.runAfterDelay(TimeRemnant.SWITCH_END + 5, () -> {
        helper.assertTrue(
          player.position().distanceTo(remnantSpot) < 2,
          "Player should come out by the remnant's old spot"
        );
        helper.assertTrue(
          remnant.position().distanceTo(start) < 3,
          "Remnant should come out by the player's old spot"
        );
        helper.succeed();
      });
    });
  }

  @GameTest(template = "empty", timeoutTicks = 100)
  @SuppressWarnings("removal")
  public static void evilRemnantHuntsItsSummoner(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SUPER_SPEED);
    PowerActivation.setActive(player, Power.SUPER_SPEED, true);
    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);

    TimeRemnants.summon(player, true);
    TimeRemnant remnant = TimeRemnants.get(player);
    helper.assertTrue(
      remnant != null && remnant.isEvil(),
      "An evil remnant should appear"
    );
    helper.assertTrue(remnant.getMaxHealth() == 30, "It should have 30 health");

    helper.runAfterDelay(50, () -> {
      helper.assertTrue(
        remnant.getTarget() == player,
        "It should go after its summoner"
      );

      TimeRemnants.command(player, RemnantCommand.DISMISS, -1, BlockPos.ZERO);
      SpeedAbilities.use(player, SpeedAbility.TIME_REMNANT);
      helper.assertTrue(
        remnant.script() == TimeRemnant.Script.NONE,
        "It must ignore orders and dismissal"
      );

      remnant.hurt(player.damageSources().playerAttack(player), 100);
      helper.assertTrue(
        remnant.isDeadOrDying(),
        "Its summoner should be able to kill it"
      );
      helper.succeed();
    });
  }

  @SuppressWarnings("removal")
  private static ServerPlayer swarmPlayer(GameTestHelper helper) {
    ServerPlayer player = helper.makeMockServerPlayerInLevel();
    player.getData(ModAttachments.POWERS).grant(Power.SWARM);
    PowerActivation.setActive(player, Power.SWARM, true);
    Vec3 start = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
    player.teleportTo(start.x, start.y, start.z);
    return player;
  }

  @GameTest(template = "empty")
  public static void swarmCubeWaitsForRoom(GameTestHelper helper) {
    ServerPlayer player = swarmPlayer(helper);

    player.setShiftKeyDown(true);
    SwarmForm.tick(player);
    helper.assertTrue(
      SwarmForm.mode(player) == SwarmState.Mode.CUBE,
      "Sneaking should fold into the cube"
    );
    helper.assertTrue(
      player.getBbHeight() < 0.7f,
      "The cube's hitbox should be small"
    );

    helper.setBlock(new BlockPos(0, 2, 0), Blocks.STONE); // a ceiling 1 block up
    player.setShiftKeyDown(false);
    SwarmForm.tick(player);
    helper.assertTrue(
      SwarmForm.mode(player) == SwarmState.Mode.CUBE,
      "Can't unfold without room"
    );

    helper.setBlock(new BlockPos(0, 2, 0), Blocks.AIR);
    SwarmForm.tick(player);
    helper.assertTrue(
      SwarmForm.mode(player) == SwarmState.Mode.BODY,
      "Unfolds once there's room"
    );
    helper.assertTrue(player.getBbHeight() > 1.5f, "Full size again");
    helper.succeed();
  }

  @GameTest(template = "empty")
  public static void swarmSmothersAMob(GameTestHelper helper) {
    ServerPlayer player = swarmPlayer(helper);
    Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 0));

    SwarmForm.smother(player, pig.getId());
    helper.assertTrue(
      SwarmForm.mode(player) == SwarmState.Mode.SMOTHER,
      "Left click on a mob should smother it"
    );

    helper.succeedWhen(() -> {
      SwarmForm.tick(player); // mock players don't tick on their own
      helper.assertTrue(
        pig.getHealth() < pig.getMaxHealth(),
        "The mob should be losing health"
      );
    });
  }

  @GameTest(template = "empty")
  public static void swarmTransferRebuildsThere(GameTestHelper helper) {
    ServerPlayer player = swarmPlayer(helper);
    BlockPos dest = helper.absolutePos(new BlockPos(3, 1, 0));

    SwarmForm.startTransfer(player, dest);
    helper.assertTrue(
      SwarmForm.mode(player) == SwarmState.Mode.TRANSFER,
      "Transfer should start"
    );

    helper.succeedWhen(() -> {
      SwarmForm.tick(player);
      helper.assertTrue(
        SwarmForm.mode(player) == SwarmState.Mode.BODY,
        "The body should rebuild"
      );
      helper.assertTrue(
        player.position().distanceTo(Vec3.atBottomCenterOf(dest)) < 0.01,
        "...at the transfer spot"
      );
    });
  }

  @GameTest(template = "empty")
  public static void swarmFallsAndBlastsNeverKill(GameTestHelper helper) {
    ServerPlayer player = swarmPlayer(helper);
    player.setHealth(4f);

    // a fresh mock player is spawn-protected, so feed the damage events straight to the swarm
    DamageContainer fall = new DamageContainer(
      player.damageSources().fall(),
      100f
    );
    LivingIncomingDamageEvent incoming = new LivingIncomingDamageEvent(
      player,
      fall
    );
    SwarmForm.onIncomingDamage(player, incoming);
    helper.assertTrue(incoming.getAmount() == 50f, "Falls do half damage");
    LivingDamageEvent.Pre hit = new LivingDamageEvent.Pre(player, fall);
    SwarmForm.onDamage(player, hit);
    helper.assertTrue(hit.getNewDamage() <= 3f, "A fall leaves half a heart");

    DamageContainer arrow = new DamageContainer(
      player.damageSources().arrow(null, null),
      5f
    );
    LivingIncomingDamageEvent shot = new LivingIncomingDamageEvent(
      player,
      arrow
    );
    SwarmForm.onIncomingDamage(player, shot);
    helper.assertTrue(shot.isCanceled(), "Projectiles pass through the swarm");
    helper.succeed();
  }
}
