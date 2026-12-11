package studio.osx2.necrocraft;

/** Local, server-side sound response; an unattended drum never assigns a combat target. */
final class GoblinWarDrum {
    private static final double RADIUS = 12;
    private GoblinWarDrum() {}

    static void heard(EntityGoblinProp drum) {
        boolean day = EntityGoblin.hamletRestHours(drum.world.getWorldTime());
        for (EntityGoblin goblin : drum.world.getEntitiesWithinAABB(EntityGoblin.class,
                drum.getEntityBoundingBox().grow(RADIUS, 3, RADIUS))) {
            if (goblin.getDistanceSq(drum) > RADIUS * RADIUS) continue;
            goblin.hearWarDrum(drum.getPosition(), day);
        }
    }
}
