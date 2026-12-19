package studio.osx2.necrocraft.terrain;

import static studio.osx2.necrocraft.terrain.TerrainNoise.*;

/**
 * The height of the ground for every vanilla Overworld biome, each one modelled on a real place
 * in the United States, Canada or Japan. Heights are in blocks; the sea surface is at 63.
 * Pure Java: the in-game generator and the preview tool both call it.
 */
public final class RealPlaces {
    public static final int SEA = 63;

    private final TerrainNoise n;

    public RealPlaces(TerrainNoise noise) { this.n = noise; }

    /** True when the biome id has a place of its own here. */
    public static boolean has(int id) {
        switch (id) {
            case 0: case 1: case 2: case 3: case 4: case 5: case 6: case 7:
            case 10: case 11: case 12: case 13: case 14: case 15: case 16: case 17: case 18: case 19:
            case 20: case 21: case 22: case 23: case 24: case 25: case 26: case 27: case 28: case 29:
            case 30: case 31: case 32: case 33: case 34: case 35: case 36: case 37: case 38: case 39:
            case 129: case 130: case 131: case 132: case 133: case 134: case 140: case 149: case 151:
            case 155: case 156: case 157: case 158: case 160: case 161: case 162: case 163: case 164:
            case 165: case 166: case 167:
                return true;
            default:
                return false;
        }
    }

    public static boolean isRiver(int id) { return id == 7 || id == 11; }

    /** Ground height at a world column for a biome (only ids for which {@link #has} is true). */
    public double height(int id, double x, double z) {
        switch (id) {
            // ---- Oceans and coasts
            case 0:   // Ocean: the Pacific shelf off Oregon
                return 46 + 5 * n.fbm(BASE, x, z, 320, 3) + 3 * n.fbm(DETAIL, x, z, 70, 2);
            case 24:  // Deep Ocean: the deep Pacific by the Japan Trench, with lone seamounts
                return 31 + 5 * n.fbm(BASE, x, z, 420, 3) + bumps(x, z, 260, 0.3, 24, 30, 70, 14, 26, CONE);
            case 10:  // Frozen Ocean: Hudson Bay, shallow with low rocky islets
                return 51 + 4 * n.fbm(BASE, x, z, 250, 3) + 16 * smooth(0.88, 0.98, n.ridged(RIDGE, x, z, 180, 3));
            case 16:  // Beach: Cannon Beach, Oregon, with Haystack-like sea stacks
                return 63.6 + 1.4 * n.fbm(DETAIL, x, z, 45, 2) + bumps(x, z, 90, 0.18, 16, 4, 7, 12, 22, STACK);
            case 26:  // Cold Beach: Peggy's Cove, Nova Scotia, bare granite humps
                return 63.4 + 3.2 * Math.abs(n.fbm(FINE, x, z, 28, 3));
            case 25:  // Stone Beach: Big Sur, California, high sea cliffs
                return 80 + 14 * n.fbm(BASE, x, z, 160, 3) + 4 * n.fbm(FINE, x, z, 25, 2);
            case 7: case 11:  // River on its own (very wide rivers): a valley floor under water
                return 57.5 + 1.5 * n.fbm(DETAIL, x, z, 60, 2);

            // ---- Plains and deserts
            case 1:   // Plains: the Great Plains and the prairie of Kansas and Saskatchewan
                return 66 + 3 * n.fbm(BASE, x, z, 420, 3) + 1.4 * n.fbm(DETAIL, x, z, 90, 2);
            case 129: { // Sunflower Plains: the Palouse, Washington, rolling loess hills
                double wx = x + 40 * n.fbm(WARP_X, x, z, 260, 2), wz = z + 40 * n.fbm(WARP_Z, x, z, 260, 2);
                return 67 + 16 * Math.pow(n.unit(BASE, wx, wz, 120, 3), 1.4);
            }
            case 2:   // Desert: the Mojave, wide flats with fields of low dunes
                return 65 + 2.2 * n.fbm(BASE, x, z, 520, 2) + 5 * dunes(x, z, 20) * n.unit(MASK, x, z, 260, 2);
            case 130: // Desert M: Great Sand Dunes, Colorado, tall dunes
                return 66 + 34 * Math.pow(dunes(x, z, 64), 1.2) * (0.35 + 0.65 * n.unit(MASK, x, z, 380, 2));
            case 17:  // Desert Hills: the bare ranges of Death Valley
                return 67 + 52 * Math.pow(n.ridged(RIDGE, x, z, 170, 4), 1.6) + 3 * n.fbm(FINE, x, z, 30, 2);

            // ---- Mountains
            case 3:   // Extreme Hills: the Rocky Mountains of Colorado
                return 78 + 95 * Math.pow(n.ridged(RIDGE, x, z, 270, 5), 1.6) + 8 * n.fbm(DETAIL, x, z, 70, 3);
            case 34: { // Extreme Hills+: Banff, Canadian Rockies, peaks over flat glacial valleys with lakes
                double r = n.ridged(RIDGE, x, z, 300, 5);
                double floor = 61.5 + 4 * n.fbm(LAKE, x, z, 90, 2);
                // A linear ramp, not smoothstep: smoothstep flattens the crests into table tops.
                double t = clamp((r - 0.3) / 0.7, 0, 1);
                return floor + 115 * Math.pow(t, 1.5) + 2 * n.fbm(FINE, x, z, 35, 2);
            }
            case 131: { // Extreme Hills M: Yosemite Valley, sheer granite walls and domes over a flat floor
                double wx = x + 50 * n.fbm(WARP_X, x, z, 300, 2), wz = z + 50 * n.fbm(WARP_Z, x, z, 300, 2);
                double v = Math.abs(n.fbm(CANYON, wx, wz, 380, 3));
                double wall = smooth(0.12, 0.21, v);
                double top = 70 + 42 * wall + 24 * wall * n.ridged(RIDGE, x, z, 200, 4);
                return top + wall * bumps(x, z, 150, 0.55, 131, 30, 55, 18, 34, DOME);
            }
            case 162: // Extreme Hills+ M: the Japanese Alps (Hida range), jagged knife ridges
                return 74 + 122 * Math.pow(sharpRidge(x, z, 210), 1.15) + 4 * n.fbm(FINE, x, z, 28, 2);
            case 20:  // Extreme Hills Edge: the Front Range foothills
                return 71 + 36 * Math.pow(n.ridged(RIDGE, x, z, 210, 4), 1.5) + 4 * n.fbm(DETAIL, x, z, 60, 2);
            case 13:  // Ice Mountains: Mount Fuji, a lone snow cone with a crater
                return 68 + 12 * n.ridged(RIDGE, x, z, 220, 3) + bumps(x, z, 460, 0.6, 13, 110, 150, 105, 125, CONE);
            case 161: // Redwood Taiga Hills M: the forested skirts of Mount Rainier
                return 74 + 40 * n.ridged(RIDGE, x, z, 230, 4) + bumps(x, z, 380, 0.7, 161, 110, 150, 70, 100, CONE);

            // ---- Forests
            case 4:   // Forest: the Great Smoky Mountains, soft rounded ridges
                return 66 + 44 * Math.pow(n.unit(BASE, x, z, 230, 4), 1.5) + 3 * n.fbm(DETAIL, x, z, 55, 2);
            case 18:  // Forest Hills: the Blue Ridge
                return 70 + 70 * Math.pow(n.unit(BASE, x, z, 260, 5), 1.5);
            case 132: // Flower Forest: the hills of Biei, Hokkaido
                return 66.5 + 13 * n.unit(BASE, x + 400, z, 140, 3);
            case 27:  // Birch Forest: the valleys of Vermont's Green Mountains
                return 67 + 24 * Math.pow(n.unit(BASE, x, z, 210, 4), 1.3);
            case 28:  // Birch Forest Hills: the White Mountains, New Hampshire
                return 72 + 62 * Math.pow(n.unit(BASE, x, z, 240, 5), 1.6) + 10 * n.ridged(RIDGE, x, z, 160, 3);
            case 155: // Birch Forest M: the Laurentians, Quebec, knobs and kettle lakes
                return shield(x, z, 64.5, 17);
            case 156: // Birch Forest Hills M: the high Laurentians
                return shield(x, z, 67, 34);
            case 29:  // Roofed Forest: Aokigahara at the foot of Fuji, a bumpy lava plain with sinkholes
                return 66 + 3 * n.fbm(BASE, x, z, 70, 2) + 2.2 * Math.abs(n.noise(FINE, x / 11, z / 11))
                        - bumps(x, z, 34, 0.2, 29, 3, 6, 3, 6, PIT);
            case 157: // Roofed Forest M: Yakushima, steep mossy ridges
                return 71 + 72 * Math.pow(n.ridged(RIDGE, x, z, 180, 5), 1.3);

            // ---- Taiga and the north
            case 5:   // Taiga: the Canadian Shield in Ontario, rocky knobs and lakes
                return shield(x, z, 64, 10);
            case 19:  // Taiga Hills: Algonquin highlands
                return shield(x, z, 66, 30);
            case 133: // Taiga M: the hills of interior Alaska and the Yukon river
                return 68 + 46 * Math.pow(n.ridged(RIDGE, x, z, 230, 4), 1.4);
            case 30: { // Cold Taiga: the Yukon flats, wide level spruce country with low knolls here and there
                double knolls = 7 * smooth(0.55, 0.85, n.unit(MASK, x, z, 340, 3)) * n.unit(BASE, x + 700, z, 120, 3);
                return 66.5 + 2.5 * n.fbm(BASE, x, z, 380, 3) + 1.2 * n.fbm(DETAIL, x, z, 70, 2) + knolls
                        - 5 * smooth(0.64, 0.8, n.unit(LAKE, x, z, 110, 2));
            }
            case 31:  // Cold Taiga Hills: the Yukon ranges
                return 74 + 72 * Math.pow(n.ridged(RIDGE, x, z, 250, 5), 1.5);
            case 158: { // Cold Taiga M: the Coast Mountains of northern British Columbia
                double r = n.ridged(RIDGE, x, z, 270, 5);
                return 64 + 105 * Math.pow(smooth(0.2, 1, r), 1.4) + 3 * n.fbm(FINE, x, z, 30, 2);
            }
            case 32:  // Mega Taiga: the Hoh valley, Olympic Peninsula
                return 66 + 26 * Math.pow(n.unit(BASE, x, z, 210, 4), 1.6) + 3 * n.fbm(DETAIL, x, z, 50, 2);
            case 33:  // Mega Taiga Hills: the Cascade foothills
                return 72 + 62 * Math.pow(n.ridged(RIDGE, x, z, 230, 5), 1.4);
            case 160: // Mega Spruce Taiga: Redwood National Park, coastal hills cut by ravines
                return 68 + 36 * Math.pow(n.unit(BASE, x, z, 180, 5), 1.4) - 9 * Math.pow(n.ridged(CANYON, x, z, 90, 2), 3);
            case 12:  // Ice Plains: the tundra and the taiga edge of the Northwest Territories, ponds and long winding eskers
                return tundra(x, z);
            case 140: // Ice Plains Spikes: Tuktoyaktuk, pingos rising from the tundra
                return tundra(x, z) + bumps(x, z, 70, 0.45, 140, 10, 18, 7, 15, PINGO);

            // ---- Islands, swamps and jungles
            case 14:  // Mushroom Island: a Hawaiian shield volcano
                return 65 + 6 * n.fbm(BASE, x, z, 150, 3) + bumps(x, z, 300, 1.0, 14, 120, 200, 35, 55, SHIELD)
                        + 3 * Math.abs(n.fbm(FINE, x, z, 40, 2));
            case 15:  // Mushroom Island Shore: black lava coast
                return 63.3 + 2 * n.fbm(FINE, x, z, 30, 2);
            case 6:   // Swampland: Louisiana bayou, land and water mixed at sea level
                return 63.2 + 1.8 * n.fbm(DETAIL, x, z, 55, 3);
            case 134: // Swampland M: the Everglades, sawgrass flats with tree islands
                return 63.0 + 1.2 * n.fbm(DETAIL, x, z, 95, 3) + bumps(x, z, 42, 0.5, 134, 6, 12, 1.5, 3, DOME);
            case 21: { // Jungle: Kauai's lowland forest, mostly level like an ordinary forest;
                       // the island's fluted green ridges rise only in some places
                double ridges = 58 * Math.pow(n.ridged(RIDGE, x + 50 * n.fbm(WARP_X, x, z, 200, 2), z, 160, 5), 1.2)
                        + 6 * n.ridged(FINE, x, z, 24, 2);
                return jungleFloor(x, z) + jungleHills(x, z) * ridges;
            }
            case 22:  // Jungle Hills: low wooded hills; the sheer Na Pali cliffs only where the ridges rise
                return jungleFloor(x, z) + 1 + 16 * Math.pow(n.unit(BASE, x + 300, z, 150, 3), 1.4)
                        + jungleHills(x, z) * 96 * Math.pow(sharpRidge(x, z, 175), 1.05);
            case 149: // Jungle M: Iriomote, Okinawa, level forest with hills in places
                return jungleFloor(x, z) + 1 + 5 * n.unit(BASE, x, z, 190, 3)
                        + jungleHills(x, z) * 46 * Math.pow(n.unit(BASE, x, z, 190, 5), 1.3);
            case 23:  // Jungle Edge: the Hawaiian lowland near Hilo
                return 66 + 9 * n.unit(BASE, x, z, 160, 3);
            case 151: // Jungle Edge M: the Hamakua coast, plateau cut by gulches
                return 77 + 8 * n.fbm(BASE, x, z, 200, 3) - 12 * smooth(0.84, 0.97, 1 - Math.abs(n.fbm(CANYON, x, z, 160, 3)));

            // ---- Savannas
            case 35:  // Savanna: California oak savanna in the Sierra foothills
                return 66 + 15 * Math.pow(n.unit(BASE, x, z, 230, 4), 1.3);
            case 36: { // Savanna Plateau: Texas Edwards Plateau, flat tops over a long escarpment
                double t = smooth(-0.12, 0.05, n.fbm(MASK, x, z, 320, 3));
                return terrace(70 + 30 * t, 6, 0.3) + 1.5 * n.fbm(FINE, x, z, 40, 2);
            }
            case 163: // Savanna M: Sedona, Arizona, red buttes over rolling scrub
                return 69 + 10 * n.fbm(BASE, x, z, 200, 3) + bumps(x, z, 95, 0.5, 163, 14, 28, 24, 54, BUTTE);
            case 164: { // Savanna Plateau M: the Columbia Plateau, basalt cut by coulees
                double c = canyon(x, z, 330);
                return canyonland(c, 68, 28 * smooth(0.86, 0.95, c), 6, x, z);
            }

            // ---- Mesas
            case 37:  // Mesa: Monument Valley, buttes on a flat desert floor
                return 66 + 3 * n.fbm(BASE, x, z, 240, 3) + bumps(x, z, 150, 0.4, 37, 16, 44, 36, 64, BUTTE);
            case 38: { // Mesa Plateau F: the Grand Canyon from the forested Kaibab rim
                double c = canyon(x, z, 420);
                return canyonland(c, 66, 58 - 58 * Math.pow(smooth(0.80, 0.97, c), 0.8), 7, x, z);
            }
            case 39: { // Mesa Plateau: Canyonlands, Utah, two-level canyons (the White Rim)
                double c = canyon(x, z, 360);
                return canyonland(c, 66, 42 - 20 * smooth(0.78, 0.86, c) - 22 * smooth(0.91, 0.97, c), 5, x, z);
            }
            case 165: // Mesa Bryce: Bryce Canyon amphitheatre (the game adds the hoodoo spires itself)
                return terrace(74 + 26 * smooth(-0.3, 0.4, n.fbm(BASE, x, z, 190, 3)), 4, 0.35);
            case 166: { // Mesa Plateau F M: Zion, deep narrow canyons with sheer walls
                double c = canyon(x, z, 300);
                return canyonland(c, 68, 72 - 72 * smooth(0.89, 0.935, c), 9, x, z);
            }
            case 167: { // Mesa Plateau M: Arches, rows of sandstone fins
                double u = (x * 0.8 + z * 0.6) / 7 + 2.2 * n.fbm(WARP_X, x, z, 120, 2);
                double fins = smooth(0.72, 0.86, Math.abs(Math.sin(u))) * n.unit(MASK, x, z, 160, 2);
                return 80 + 4 * n.fbm(BASE, x, z, 200, 2) + 18 * smooth(0.35, 0.6, fins);
            }
            default:
                return 64;
        }
    }

    // ---- shared shapes

    /** The level jungle floor: a few blocks of gentle swell, easy to walk, build and settle on. */
    private double jungleFloor(double x, double z) {
        return 66 + 4 * n.unit(BASE, x, z, 220, 3) + 1.2 * n.fbm(DETAIL, x, z, 50, 2);
    }

    /**
     * Where the jungle rises into hills and mountains: a low-frequency mask in [0, 1] that is 0 over most
     * of the jungle and reaches 1 in patches a few hundred blocks wide. The same for every jungle biome,
     * so hills continue across their borders.
     */
    private double jungleHills(double x, double z) {
        return smooth(0.6, 0.82, n.unit(MASK, x + 1300, z - 900, 900, 3));
    }

    /**
     * Plateau cut by canyons: {@code rise} blocks of terraced rock above a canyon floor at {@code floor},
     * with a thin creek on the floor line (the Colorado, the Virgin River).
     */
    private double canyonland(double c, double floor, double rise, double step, double x, double z) {
        double h = floor + terrace(Math.max(0, rise), step, 0.25) + n.fbm(FINE, x, z, 45, 2);
        if (rise < 1) h -= 5 * smooth(0.975, 0.995, c);
        return h;
    }

    /** Canadian Shield: low rounded knobs of bare rock with lakes in the hollows. */
    private double shield(double x, double z, double base, double relief) {
        double knobs = Math.pow(n.unit(BASE, x, z, 150, 4), 1.2) * relief + 3 * Math.abs(n.fbm(FINE, x, z, 38, 2));
        double lakes = smooth(0.62, 0.76, n.unit(LAKE, x, z, 95, 3)) * (7 + relief * 0.3);
        return base + knobs - lakes;
    }

    private double tundra(double x, double z) {
        double esker = 4.5 * Math.pow(n.ridged(RIDGE, x, z, 320, 2), 7);
        double ponds = 3.5 * smooth(0.62, 0.75, n.unit(LAKE, x, z, 55, 2));
        return 64 + 2.5 * n.fbm(BASE, x, z, 210, 3) + esker - ponds;
    }

    /** Ridges with the second octave sharpened again, for jagged alpine crests. */
    private double sharpRidge(double x, double z, double scale) {
        double r = n.ridged(RIDGE, x, z, scale, 6);
        double s = 1 - Math.abs(n.noise(FINE, x / (scale * 0.35), z / (scale * 0.35)));
        return soft(r * (0.8 + 0.25 * s * s * s));
    }

    /** A branching canyon network in [0, 1]: 1 on the canyon floor line. */
    private double canyon(double x, double z, double scale) {
        double wx = x + 0.18 * scale * n.fbm(WARP_X, x, z, scale * 0.6, 3);
        double wz = z + 0.18 * scale * n.fbm(WARP_Z, x, z, scale * 0.6, 3);
        return 1 - Math.abs(n.fbm(CANYON, wx, wz, scale, 4));
    }

    /** Asymmetric dune crests in [0, 1], wavelength about {@code wave} blocks. */
    private double dunes(double x, double z, double wave) {
        double u = (x * 0.94 + z * 0.34) / wave + 1.6 * n.fbm(DUNE, x, z, wave * 4, 2);
        double t = u - Math.floor(u);
        double profile = t < 0.7 ? t / 0.7 : (1 - t) / 0.3;
        return profile * profile * (3 - 2 * profile) * (0.6 + 0.4 * n.unit(DUNE, x + 900, z, wave * 3, 2));
    }

    static final int CONE = 0, DOME = 1, SHIELD = 2, BUTTE = 3, PINGO = 4, STACK = 5, PIT = 6;

    /**
     * Separate landforms scattered on a jittered grid: volcanoes, domes, buttes, pingos, sea stacks.
     * Returns the tallest one covering the column, or 0.
     */
    private double bumps(double x, double z, double cell, double chance, int salt,
                         double rMin, double rMax, double hMin, double hMax, int kind) {
        int cx0 = fastFloor(x / cell), cz0 = fastFloor(z / cell);
        double best = 0;
        double wobble = kind == BUTTE ? 1 + 0.16 * n.noise(FINE, x / 17, z / 17) : 1;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            int cx = cx0 + i, cz = cz0 + j;
            if (n.cellRandom(cx, cz, salt, 0) >= chance) continue;
            double px = (cx + 0.2 + 0.6 * n.cellRandom(cx, cz, salt, 1)) * cell;
            double pz = (cz + 0.2 + 0.6 * n.cellRandom(cx, cz, salt, 2)) * cell;
            double r = rMin + (rMax - rMin) * n.cellRandom(cx, cz, salt, 3);
            double h = hMin + (hMax - hMin) * n.cellRandom(cx, cz, salt, 4);
            double dx = x - px, dz = z - pz;
            double d = Math.sqrt(dx * dx + dz * dz) * wobble;
            double v;
            switch (kind) {
                case CONE: {
                    if (d >= r) continue;
                    double c = 1 - d / r;
                    v = h * Math.pow(c, 1.9);
                    double crater = r * 0.06;
                    if (d < crater) v -= h * 0.08 * (1 - d / crater);
                    break;
                }
                case DOME: {
                    if (d >= r) continue;
                    double q = d / r;
                    v = h * Math.pow(1 - q * q, 0.55);
                    break;
                }
                case SHIELD: {
                    if (d >= r) continue;
                    double q = d / r;
                    v = h * Math.pow(1 - q * q, 1.6);
                    break;
                }
                case BUTTE: {
                    if (d >= r * 1.4) continue;
                    if (d < r * 0.8) v = h;
                    else if (d < r * 0.9) v = h * (1 - 0.72 * smooth(r * 0.8, r * 0.9, d));
                    else v = h * 0.28 * (1 - smooth(r * 0.9, r * 1.4, d));
                    v = terrace(v, 5, 0.4);
                    break;
                }
                case PINGO: {
                    if (d >= r) continue;
                    double c = 1 - d / r;
                    v = h * Math.pow(c, 0.85);
                    if (d < r * 0.25) v -= h * 0.35 * (1 - d / (r * 0.25));
                    break;
                }
                case STACK: {
                    if (d >= r) continue;
                    v = h * (1 - smooth(r * 0.6, r, d));
                    break;
                }
                default: { // PIT
                    if (d >= r) continue;
                    v = h * (1 - smooth(r * 0.5, r, d));
                }
            }
            if (v > best) best = v;
        }
        return best;
    }
}
