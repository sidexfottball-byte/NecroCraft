package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

final class RuneTempleBigForgearchive {
    private RuneTempleBigForgearchive() {}

    static RuneTempleBigBuilder plan(int meta) {
        if (meta==8) return foundry();
        if (meta==15) return archive();
        throw new IllegalArgumentException("Unsupported temple "+meta);
    }

    private static RuneTempleBigBuilder foundry() {
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(8,-2,29,false);
        Block red=Blocks.RED_SANDSTONE, wall=Blocks.HARDENED_CLAY;
        Block rib=Blocks.NETHER_BRICK, lamp=LairDecor.PLAGUE_LIGHT;
        b.room(0,6,38,25,54,0,9,red,wall,rib,lamp);
        b.room(1,6,7,25,27,2,13,red,wall,rib,lamp);
        b.room(2,37,7,56,27,4,12,red,wall,rib,lamp);
        b.room(3,37,38,56,54,2,16,red,wall,rib,lamp);

        // Sectional industrial skyline: paired furnace stacks, transverse workshop
        // ridges, and a taller service roof over the guard hall.
        roof(b,5,37,26,55,10,wall,rib);
        roof(b,5,6,26,28,14,red,rib);
        roof(b,36,6,57,28,13,wall,rib);
        roof(b,36,37,57,55,17,red,rib);
        for (int x:new int[]{9,21}) {
            b.box(x-2,14,9,x+2,17,13,rib);
            for(int y=18;y<=27;y++)b.ring(x-1,10,x+1,12,y,rib);
            b.ring(x-2,9,x+2,13,28,red);
        }
        for (int x:new int[]{39,54}) {
            b.box(x,17,39,x+2,23,41,rib);
            b.ring(x-1,38,x+3,42,24,red);
        }
        // Masonry ribs and recessed forge beds; keep the central fighting floor open.
        for(int z=9;z<=25;z+=4) {
            b.box(5,2,z,5,11,z+1,rib);
            b.box(57,4,z,57,10,z+1,rib);
            b.box(39,5,z,41,5,z+1,rib);
            b.put(40,6,z,LairDecor.NECRO_BRAZIER);
        }
        for(int z=40;z<=52;z+=4) {
            b.box(58,0,z,59,13,z+1,red);
            b.put(55,6,z,lamp);
            b.box(38,3,z,38,10,z,rib);
        }
        for(int x=9;x<=22;x+=4) {
            b.box(x,1,40,x+1,2,41,rib);
            b.put(x,3,40,LairDecor.NECRO_BRAZIER);
        }
        b.connect(0,1,rib,red,lamp);
        b.connect(1,2,rib,red,lamp);
        b.connect(2,3,rib,red,lamp);
        b.entrance(rib,red,lamp);
        b.box(9,0,61,11,7,63,red);
        b.box(20,0,61,22,7,63,red);
        b.box(9,7,61,22,8,63,rib);
        b.put(10,5,63,lamp);
        b.put(21,5,63,lamp);
        return b;
    }

    private static void roof(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int y,Block skin,Block trim) {
        for(int layer=0;layer<5;layer++) {
            b.box(x0+layer,y+layer,z0,x1-layer,y+layer,z1,skin);
            b.ring(x0+layer,z0,x1-layer,z1,y+layer,trim);
        }
    }

    private static RuneTempleBigBuilder archive() {
        RuneTempleBigBuilder b=new RuneTempleBigBuilder(15,-17,10,true);
        Block stone=LairDecor.PLAGUE_BRICK, trim=Blocks.STONEBRICK;
        Block lamp=LairDecor.PLAGUE_LIGHT;
        b.room(0,7,34,25,49,-8,0,stone,trim,stone,lamp);
        b.room(1,7,6,25,23,-13,-3,stone,trim,stone,lamp);
        b.room(2,37,6,56,23,-14,-4,trim,stone,trim,lamp);
        b.room(3,37,34,56,51,-13,0,stone,trim,stone,lamp);

        // Recessed stacks around each perimeter with light wells and a high dark rib
        // over the reading aisle. The central panels and actors have free headroom.
        stack(b,8,35,23,35,-8,Blocks.BOOKSHELF,lamp);
        stack(b,8,22,22,22,-13,Blocks.BOOKSHELF,lamp);
        stack(b,39,7,54,7,-14,Blocks.BOOKSHELF,lamp);
        stack(b,39,50,54,50,-13,Blocks.BOOKSHELF,lamp);
        for(int z=37;z<=47;z+=5) {
            b.box(54,-12,z,54,-3,z,stone);
            b.put(53,-6,z,lamp);
            b.put(39,-6,z,lamp);
        }
        for(int z=9;z<=20;z+=5) {
            b.box(55,-13,z,55,-8,z,trim);
            b.put(54,-8,z,lamp);
            b.box(8,-12,z,8,-7,z,stone);
            b.put(9,-7,z,lamp);
        }
        b.connect(0,1,stone,trim,lamp);
        b.connect(1,2,stone,trim,lamp);
        b.connect(2,3,stone,trim,lamp);
        b.entrance(stone,trim,lamp);

        // The archive remains recessed behind a broken arcade extending across the
        // hillside. Its centre vault marks the working southern stair.
        for(int base:new int[]{3,24,35,46}) {
            b.box(base,0,55,base+1,5,57,stone);
            b.box(base+9,0,55,base+10,5,57,stone);
            b.box(base,5,55,base+10,6,57,trim);
            b.box(base+2,7,56,base+8,7,56,stone);
            b.put(base+1,3,57,lamp);
            b.put(base+9,3,57,lamp);
        }
        b.box(10,0,60,12,7,63,stone);
        b.box(20,0,60,22,7,63,stone);
        b.box(10,7,60,22,8,63,trim);
        b.box(13,9,61,19,9,62,stone);
        b.put(16,8,63,lamp);
        return b;
    }

    private static void stack(RuneTempleBigBuilder b,int x0,int z0,int x1,int z1,int floor,Block shelf,Block lamp) {
        for(int x=x0;x<=x1;x++) {
            if((x-x0)%5==4)b.put(x,floor+3,z0,lamp);
            else b.box(x,floor+1,z0,x,floor+3,z1,shelf);
        }
    }
}
