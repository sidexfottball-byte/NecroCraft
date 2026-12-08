package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

import java.util.HashMap;
import java.util.Map;

final class AbyssGeneratorDefense {
    enum Bridge { OK, ALREADY, SHORT, LOCKED }

    /** The player owns exactly as many connectors as the working route needs. */
    static final int LIMIT = Integer.bitCount(AbyssWiring.SOLUTION);
    static final BlockPos SPARES=new BlockPos(-11,1,-20);
    static final IBlockState SPARE_BOX=Blocks.DROPPER.getDefaultState().withProperty(BlockDirectional.FACING,EnumFacing.UP);
    private static final String KEY="necrocraft.abyss_defense.";
    private static final int NETWORK_VERSION=1;
    private static final int[] WAVE_AT={0,32,64};
    private final AbyssLightRoom lights;
    private final Map<BlockPos,AbyssWiring.Cell> cells=new HashMap<>();
    private int bridged;
    boolean running;
    /** Set by the first blow that lands on the generator. */
    boolean struck;
    int charge, wave, spawned;
    long pausedUntil;

    AbyssGeneratorDefense(AbyssLightRoom lights) {
        this.lights=lights;
        for (AbyssWiring.Cell cell:AbyssWiring.CELLS) cells.put(lights.worldPos(cell.local()),cell);
    }

    BlockPos generator() { return lights.worldPos(AbyssWiring.CELLS.get(AbyssWiring.GENERATOR_INDEX).local()); }
    private BlockPos spares() { return lights.worldPos(SPARES); }

    int bridgedCount() {return Integer.bitCount(bridged);}
    int repairedCount() {return bridgedCount();}
    boolean repaired() {return AbyssWiring.evaluate(bridged).connected;}

    /** Closes one break. A bridge that would let energy reach a grounding plate is refused. */
    Bridge bridge(int gap) {
        if (running) return Bridge.LOCKED;
        int bit=1<<gap;
        if ((bridged&bit)!=0) return Bridge.ALREADY;
        if (AbyssWiring.evaluate(bridged|bit).shorted) return Bridge.SHORT;
        bridged|=bit;
        return Bridge.OK;
    }

    boolean unbridge(int gap) {
        int bit=1<<gap;
        if (running || (bridged&bit)==0) return false;
        bridged&=~bit;
        return true;
    }

    boolean handles(BlockPos pos,Block block) {
        if (pos.equals(spares()) && block==Blocks.DROPPER) return true;
        AbyssWiring.Cell cell=cells.get(pos);
        if (cell!=null) {
            switch (cell.kind) {
                case CABLE_X:
                case CABLE_Z: return block==AbyssControls.CABLE && cell.gap>=0;
                case GROUND: return block==Blocks.IRON_TRAPDOOR;
                case SCORCH: return block==Blocks.COAL_BLOCK;
                default: break;
            }
        }
        return lights.generatorAt(pos,block)>=0;
    }

    private static int connectors(EntityPlayer player) {
        int held=0;
        for (ItemStack stack:player.inventory.mainInventory)
            if (stack.getItem()==AbyssControls.CONNECTOR) held+=stack.getCount();
        return held;
    }

    boolean use(WorldServer world,EntityPlayer player,BlockPos pos,Block block) {
        if (lights.complete()) { notice(player,"complete"); return false; }
        if (pos.equals(spares())) {
            int allowed=LIMIT-connectors(player)-bridgedCount();
            if (allowed<=0) {
                notice(player,"box_empty");
                return false;
            }
            if (!player.inventory.addItemStackToInventory(new ItemStack(AbyssControls.CONNECTOR,allowed))) {
                notice(player,"inventory");
                return false;
            }
            world.playSound(null,pos,SoundEvents.BLOCK_CHEST_OPEN,SoundCategory.BLOCKS,.7F,1F);
            notice(player,"spare");
            return false;
        }
        AbyssWiring.Cell cell=cells.get(pos);
        if (cell!=null && cell.kind==AbyssWiring.Kind.GROUND) { notice(player,"ground"); return false; }
        if (cell!=null && cell.kind==AbyssWiring.Kind.SCORCH) { notice(player,"scorched"); return false; }
        if (cell!=null && cell.cable() && cell.gap>=0) return useBreak(world,player,pos,cell.gap);
        if (lights.generatorAt(pos,block)!=0 || !repaired()) { repairNotice(player); return false; }
        if (running) { report(player,world.getTotalWorldTime()); return false; }
        running=true;
        world.playSound(null,pos,SoundEvents.BLOCK_LEVER_CLICK,SoundCategory.BLOCKS,.9F,.78F);
        notice(player,"started");
        return true;
    }

    private boolean useBreak(WorldServer world,EntityPlayer player,BlockPos pos,int gap) {
        if ((bridged>>gap&1)!=0) {
            if (!player.isSneaking()) { repairNotice(player); return false; }
            if (!unbridge(gap)) { notice(player,"locked"); return false; }
            if (!player.isCreative() && !player.inventory.addItemStackToInventory(new ItemStack(AbyssControls.CONNECTOR)))
                player.dropItem(new ItemStack(AbyssControls.CONNECTOR),false);
            world.playSound(null,pos,SoundEvents.BLOCK_ANVIL_HIT,SoundCategory.BLOCKS,.5F,.8F);
            notice(player,"unbridged");
            return true;
        }
        if (running) { notice(player,"locked"); return false; }
        int slot=player.inventory.getSlotFor(new ItemStack(AbyssControls.CONNECTOR));
        if (slot<0 && !player.isCreative()) { notice(player,"missing"); return false; }
        if (bridge(gap)==Bridge.SHORT) {
            shortCircuit(world,player,pos);
            return false;
        }
        if (slot>=0 && !player.isCreative()) player.inventory.decrStackSize(slot,1);
        world.playSound(null,pos,SoundEvents.BLOCK_ANVIL_PLACE,SoundCategory.BLOCKS,.65F,1.3F);
        repairNotice(player);
        return true;
    }

    private void shortCircuit(WorldServer world,EntityPlayer player,BlockPos pos) {
        world.playSound(null,pos,SoundEvents.ENTITY_LIGHTNING_IMPACT,SoundCategory.BLOCKS,.45F,1.7F);
        world.spawnParticle(EnumParticleTypes.CRIT_MAGIC,pos.getX()+.5,pos.getY()+.45,pos.getZ()+.5,18,.3,.12,.3,.25);
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,8,.2,.1,.2,.02);
        if (!player.isCreative()) player.attackEntityFrom(DamageSource.LIGHTNING_BOLT,3F);
        notice(player,"short");
    }

    void repairNotice(EntityPlayer player) {
        if (repaired()) notice(player,"repaired");
        else player.sendStatusMessage(new TextComponentTranslation(KEY+"repair_progress",bridgedCount(),LIMIT),true);
    }

    void install(WorldServer world) {
        BlockPos stock=spares();
        if (world.isBlockLoaded(stock,false) && world.isAirBlock(stock)) world.setBlockState(stock,SPARE_BOX,2);
        AbyssWiring.State net=AbyssWiring.evaluate(bridged);
        EnumFacing right=lights.forward.rotateY();
        for (AbyssWiring.Cell cell:AbyssWiring.CELLS) {
            if (cell.kind==AbyssWiring.Kind.GENERATOR) continue;
            BlockPos pos=lights.worldPos(cell.local());
            if (!world.isBlockLoaded(pos,false)) continue;
            IBlockState old=world.getBlockState(pos);
            Block block=old.getBlock();
            if (block!=Blocks.AIR && block!=AbyssControls.CABLE && block!=LairDecor.GREY_CAGE
                    && block!=Blocks.COAL_BLOCK && block!=Blocks.IRON_TRAPDOOR) continue;
            boolean closed=cell.gap<0 || (bridged>>cell.gap&1)!=0;
            IBlockState state=AbyssWiring.state(cell,net.live[cell.index],closed,right,lights.forward);
            if (!old.equals(state)) world.setBlockState(pos,state,2);
        }
    }

    void signal(WorldServer world,long tick) {
        if (lights.complete()) return;
        AbyssWiring.State net=AbyssWiring.evaluate(bridged);
        boolean paused=tick<pausedUntil;
        for (int tries=0;tries<10;tries++) {
            AbyssWiring.Cell cell=AbyssWiring.CELLS.get(world.rand.nextInt(AbyssWiring.CELLS.size()));
            if (!net.live[cell.index] || !cell.cable()) continue;
            BlockPos pos=lights.worldPos(cell.local());
            world.spawnParticle(EnumParticleTypes.REDSTONE,pos.getX()+.5,pos.getY()+.41,pos.getZ()+.5,0,paused?1:.92,paused?.13:.61,.08,1);
            return;
        }
    }

    boolean advance(long now) {
        int previous=charge;
        if (now>=pausedUntil) charge=Math.min(100,charge+4);
        int lit=charge>=64?2:charge>=32?1:0;
        lights.powered=lit==2?5:lit==1?4:0;
        return charge!=previous;
    }

    boolean nextWave(boolean empty) {
        if (!empty || spawned<wave || wave>=WAVE_AT.length || charge<WAVE_AT[wave]) return false;
        wave++;
        spawned=0;
        return true;
    }

    boolean done(boolean empty) {return wave==WAVE_AT.length && spawned==wave && empty && charge==100;}

    void strike(WorldServer world) {
        struck=true;
        pausedUntil=world.getTotalWorldTime()+50;
        BlockPos pos=generator();
        world.playSound(null,pos,SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.BLOCKS,.75F,.87F);
        for (int i=0;i<5;i++)
            world.spawnParticle(EnumParticleTypes.REDSTONE,pos.getX()+.28+world.rand.nextDouble()*.44,
                    pos.getY()+.7,pos.getZ()+.28+world.rand.nextDouble()*.44,0,1,.05,.04,1);
    }

    void report(EntityPlayer player,long now) {
        player.sendStatusMessage(new TextComponentTranslation(KEY+(now<pausedUntil?"stalled":"progress"),
                charge,Math.max(1,wave),WAVE_AT.length),true);
    }

    static void notice(EntityPlayer player,String key) {
        player.sendStatusMessage(new TextComponentTranslation(KEY+key),true);
    }

    NBTTagCompound save() {
        NBTTagCompound tag=new NBTTagCompound();
        tag.setInteger("Network",NETWORK_VERSION);
        tag.setInteger("Bridged",bridged);
        tag.setBoolean("Running",running);
        tag.setBoolean("Struck",struck);
        tag.setInteger("Charge",charge);
        tag.setInteger("Wave",wave);
        tag.setInteger("Spawned",spawned);
        tag.setLong("PausedUntil",pausedUntil);
        return tag;
    }

    void load(NBTTagCompound tag) {
        if (tag.getInteger("Network")>=NETWORK_VERSION) {
            bridged=tag.getInteger("Bridged")&((1<<AbyssWiring.GAPS)-1);
        } else {
            // The old straight cable with three breaks is gone: a finished or started repair keeps the working route.
            boolean repairedBefore=tag.getBoolean("Repaired") || (tag.getInteger("RepairedMask")&7)==7 || tag.getBoolean("Running");
            bridged=repairedBefore?AbyssWiring.SOLUTION:0;
        }
        if (AbyssWiring.evaluate(bridged).shorted) bridged=0;
        running=repaired() && tag.getBoolean("Running");
        struck=tag.getBoolean("Struck");
        charge=MathHelper.clamp(tag.getInteger("Charge"),0,100);
        wave=MathHelper.clamp(tag.getInteger("Wave"),0,WAVE_AT.length);
        spawned=MathHelper.clamp(tag.getInteger("Spawned"),0,wave);
        pausedUntil=tag.getLong("PausedUntil");
    }
}
