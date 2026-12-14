package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;

/** Three reliefs on separate rails. Perspective is a clue, never a camera or FOV check. */
final class VoidFacePuzzle {
    private static final int[] START = {-3, 2, -2};
    private static final int[] TOP = {18, 11, 6}, Z = {7, 5, 3};
    private static final String[] NAME = {"Лоб", "Нос", "Челюсть"};
    // Each line starts on the vertical seam and is mirrored outwards.
    private static final String[][] MASK = {
        { "*..p.....p", "*p.pp...pp", "*ppQQppppp", "*qQQQQQppQ",
          "*QpppQQQQp", "*Q###pppp#", "*##LIL###p", "*Q######Qp" },
        { "*pQQQQQQp", "*QppQQQpQ", "*QQppQpQp", "*Q##QpQQ", "*ppppppp" },
        { "*#######", "*F#F#FFp", "*ppQQpp", "*QQQpp" }
    };
    private static final String[] HANDLES = {"face_brow","face_nose","face_jaw"};

    private static IBlockState tile(char c, boolean locked, EnumFacing facing) {
        String id;
        switch (c) {
            case '*': id = locked ? "face_jade" : "face_seam"; break;
            case 'p': id = "face_rim"; break;
            case 'Q': id = "face_plate"; break;
            case 'q': id = "face_rivet"; break;
            case 'L': id = "face_lens"; break;
            case 'I': id = "face_pupil"; break;
            case 'F': id = "face_fang"; break;
            case '#': id = "face_depth"; break;
            default: return Blocks.AIR.getDefaultState();
        }
        return VoidRelics.state(id, facing);
    }

    private static char pixel(int piece, int row, int x) {
        String mask = MASK[piece][row];
        return Math.abs(x) < mask.length() ? mask.charAt(Math.abs(x)) : '.';
    }

    static void build(QueenDungeonBuilder b, int mid) {
        EnumFacing facing = b.voidFacing();
        IBlockState base = VoidRelics.state("face_base",facing),
            border = VoidRelics.state("face_outline",facing),
            inlay = VoidRelics.state("face_floor",facing),
            eye = VoidRelics.state("face_eye",facing),
            fin = VoidRelics.state("face_stem",facing),
            hub = VoidRelics.state("face_rivet",facing),
            rail = VoidRelics.state("face_rail",facing);
        // Suspended frame with a free path underneath, and a pair of immovable plumb marks.
        for (int side : new int[]{-1, 1}) {
            int x = side * 16;
            b.box(x-1, 1, mid+2, x+1, 17, mid+8, base);
            b.box(x-2, 1, mid+1, x+2, 2, mid+9, border);
            b.box(x-2, 17, mid+1, x+2, 18, mid+9, border);
            b.column(x, mid+1, 3, 16, fin);
            for (int h : new int[]{4, 9, 14}) {
                b.box(x-1, h, mid+1, x+1, h, mid+1, fin);
                b.put(x, h, mid+1, hub);
            }
            b.column(side*14, mid+5, 17, 19, base);
        }
        b.box(-15, 19, mid+6, 15, 19, mid+7, base);
        b.box(-1, 19, mid+6, 1, 19, mid+6, border);
        b.put(0, 19, mid+6, hub);
        b.put(0, 0, mid+3, eye);
        for (int i=0; i<3; i++) {
            int height = TOP[i] - MASK[i].length / 2;
            b.box(-15, height, mid+Z[i]+1, 15, height, mid+Z[i]+1, rail);
            for (int row=0; row<MASK[i].length; row++)
                for (int x=-9; x<=9; x++) {
                    char c = pixel(i,row,x);
                    if (c != '.') b.put(START[i]+x, TOP[i]-row, mid+Z[i], tile(c,false,facing));
                }
        }
        // Eye-shaped observation mosaic, three separate handles and one common viewing position.
        for (int x=-5; x<=5; x++) {
            int r = (5 - Math.abs(x))/2;
            b.box(x,0,mid-14-r,x,0,mid-14+r,inlay);
            b.put(x,0,mid-14-r,border);
            b.put(x,0,mid-14+r,border);
        }
        b.box(-1,0,mid-15,1,0,mid-13,base);
        b.put(0,0,mid-14,eye);
        for (int i=0; i<3; i++) {
            int x = (i-1)*2;
            b.put(x,0,mid-12,eye);
            b.put(x,1,mid-12,VoidRelics.state(HANDLES[i],facing));
        }
    }

    private static int shift(VoidWing v, int i) {
        String key = "FaceSlide"+i;
        return v.state.hasKey(key) ? v.state.getInteger(key) : START[i];
    }

    static boolean use(WorldServer w, VoidWing v, EntityPlayerMP p, BlockPos pos) {
        for (int i=0; i<3; i++) {
            if (!v.at((i-1)*2,1,-12).equals(pos)) continue;
            int old = shift(v,i);
            if (old == 0) {
                p.sendStatusMessage(new TextComponentString("§a"+NAME[i]+": замок закрыт"),true);
                return false;
            }
            int next = Math.floorMod(old + (p.isSneaking() ? -1 : 1) + 3,7)-3;
            for (int row=0; row<MASK[i].length; row++)
                for (int x=-12; x<=12; x++) {
                    char from = pixel(i,row,x-old), to = pixel(i,row,x-next);
                    if (from != to)
                        w.setBlockState(v.at(x,TOP[i]-row,Z[i]), tile(to,next==0,v.facing),2);
                }
            v.state.setInteger("FaceSlide"+i,next);
            v.slide(w,v.at(0,0,-14),192+i,next-old);
            if (next == 0) w.setBlockState(pos,VoidRelics.state("face_closed",v.facing),2);
            p.sendStatusMessage(new TextComponentString(next == 0 ? "§a"+NAME[i]+": зафиксировано"
                : "§d"+NAME[i]+" §f"+(next<0 ? "→" : "←")+"  §7ПКМ →   Shift + ПКМ ←"),true);
            return shift(v,0)==0 && shift(v,1)==0 && shift(v,2)==0;
        }
        return false;
    }

    static boolean tick(WorldServer w, VoidWing v, List<EntityPlayerMP> players) {
        if (w.getTotalWorldTime()%40 < 2)
            for (EntityPlayerMP p : players)
                if (Math.abs(v.x(p))<5 && Math.abs(v.z(p)+14)<4)
                    p.sendStatusMessage(new TextComponentString(
                        "§dГлаз §7· §fЛоб   Нос   Челюсть §7· §fПКМ →   Shift + ПКМ ←"),true);
        return false;
    }

    private VoidFacePuzzle() {}
}
