package com.daldon.northernbiomes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import java.util.*;

/** Original procedural conifers. Staggered boughs, drooping outer needles, and a narrow leader. */
public final class NordicTreeFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean giant,medium,avoidOverlap;
    public NordicTreeFeature(boolean giant) { this(giant?2:0); }
    public NordicTreeFeature(int size) { this(size,false); }
    public NordicTreeFeature(int size,boolean avoidOverlap) { super(NoneFeatureConfiguration.CODEC); this.giant=size==2; this.medium=size==1;this.avoidOverlap=avoidOverlap; }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int style = random.nextInt(3); // tall spire, open whorls, gently asymmetric
        int height = giant ? (style == 0 ? 44 + random.nextInt(9) : 38 + random.nextInt(10)) : medium ? 25+random.nextInt(8) : 12 + random.nextInt(7);
        int width = giant ? 2 : 1;
        int center = width / 2;
        if (origin.getY() + height + 4 >= level.getMaxBuildHeight() || origin.getY() <= level.getMinBuildHeight() + 3) return false;
        Map<BlockPos, Direction.Axis> logs = new LinkedHashMap<>();
        Set<BlockPos> foliage = new LinkedHashSet<>();
        BlockPos core = origin.offset(center, 0, center);
        // A 2x2 sapling remains the anchor. Natural trees may span a shallow dip,
        // but no solid player blocks, fluids or existing trunks are overwritten.
        Set<BlockPos> raisedSoil=new HashSet<>();
        for (int x=0; x<width; x++) for (int z=0; z<width; z++) {
            BlockPos base = origin.offset(x,0,z);
            if(giant&&soil(level,base)&&replaceable(level,base.above())){raisedSoil.add(base);continue;}
            BlockPos foot = base;
            while (foot.getY() > origin.getY()-2 && replaceable(level, foot.below())) foot=foot.below();
            if (!soil(level,foot.below()) || !replaceable(level,foot)) return false;
            for (int y=foot.getY();y<origin.getY();y++) logs.put(new BlockPos(base.getX(), y, base.getZ()), Direction.Axis.Y);
        }
        // Taper the thick base into a narrow, continuous central leader.
        for (int y=0;y<height;y++) {
            int w = y < (giant?5:1) ? width : 1;
            int off = w==1 ? center : 0;
            for(int x=0;x<w;x++) for(int z=0;z<w;z++){BlockPos p=origin.offset(off+x,y,off+z);if(!raisedSoil.contains(p))logs.put(p,Direction.Axis.Y);}
        }
        if (giant) for (Direction dir:Direction.Plane.HORIZONTAL) {
            int distance = width == 3 ? 2 : 1;
            int rootLength = 1 + random.nextInt(2);
            for(int j=0;j<rootLength;j++) {
                BlockPos p=core.relative(dir,distance+j);
                if (level.ensureCanWrite(p) && replaceable(level,p) && soil(level,p.below())) logs.putIfAbsent(p,dir.getAxis());
                else break;
            }
        }
        // Branches are placed in offset whorls with gaps, not spherical foliage or
        // repeated perfect cones. Each bough has its own direction, droop and tips.
        int first = giant ? 7+random.nextInt(4) : medium?5+random.nextInt(3):3+random.nextInt(2);
        double maxReach = giant ? (style==0 ? 4.5 : style==1 ? 5.6 : 5.0) : medium?3.9:2.3;
        double phase = random.nextDouble()*Math.PI*2;
        for(int y=first, whorl=0; y<height-3; whorl++) {
            double fraction=(double)(height-y)/(height-first);
            double reach=.7+maxReach*Math.pow(fraction,0.88);
            int arms=giant||medium ? 3+random.nextInt(2) : 3;
            double spin = phase+whorl*1.17+random.nextDouble()*.65;
            for(int arm=0;arm<arms;arm++) {
                double angle=spin+2*Math.PI*arm/arms+(random.nextDouble()-.5)*.49;
                double asymmetry=giant&&style!=1?.86+.14*Math.cos(angle-phase):1;
                double length=Math.max(1.0,reach*asymmetry*(.72+random.nextDouble()*.40));
                int lift=(random.nextInt(3)==0 && giant) ? 1 : 0;
                BlockPos start=core.above(y+lift);
                // Low branches hang at their tips; upper boughs gently rise into the spire.
                double droop=(giant?1.9:medium?1.2:.65)*(0.55+random.nextDouble()*.65)*fraction;
                if(style==1)droop*=.75;
                branch(logs,foliage,start,angle,length,droop,giant||medium,style,fraction,random);
            }
            // Bridge only the core of nearby whorls, keeping visible outer gaps.
            lobe(foliage,core.above(y+1),0,1.25,1.15,.9,random);
            y += giant ? (fraction>.35?5+random.nextInt(2):4+random.nextInt(2)) : medium?4+random.nextInt(2):3+random.nextInt(2);
        }
        // Compact crown and tapered needle-covered pointed tip.
        for (int y=height-(giant?6:4); y<=height+1; y++) {
            double t = (double)(height+1-y)/(giant?7:5);
            double r = .52 + (giant?1.55:medium?1.3:1.0)*Math.max(0,t);
            lobe(foliage,core.above(y),phase,r,r, .8,random);
        }
        foliage.add(core.above(height+1));
        // Check before modifying anything. Bushes and grass may be replaced,
        // trunks, rocks, containers and structures cannot.
        for(BlockPos p:logs.keySet()) if(!level.ensureCanWrite(p) || !replaceable(level,p)
                ||avoidOverlap&&level.getBlockState(p).is(BlockTags.LEAVES))return false;
        foliage.removeAll(logs.keySet());
        if(avoidOverlap){
            // A few touching needles are natural; merging two whole crowns,
            // or growing through the neighboring trunk, is not.
            int overlap=0;
            for(BlockPos p:foliage){
                if(!level.ensureCanWrite(p))continue;
                BlockState old=level.getBlockState(p);
                if(old.is(BlockTags.LOGS)||old.is(BlockTags.LEAVES))overlap++;
            }
            if(overlap>Math.max(3,foliage.size()/12))return false;
        }
        foliage.removeIf(p-> !level.ensureCanWrite(p)||!replaceable(level,p)||NorthernBiomes.barren(level.getBiome(p)));
        // Vanilla's six-block leaf-support distance is maintained along every bough.
        Map<BlockPos,Integer> distance=new HashMap<>(); ArrayDeque<BlockPos> queue=new ArrayDeque<>();
        for(BlockPos p:logs.keySet()){distance.put(p,0);queue.add(p);}
        while(!queue.isEmpty()){
            BlockPos p=queue.removeFirst();int d=distance.get(p);if(d>=6)continue;
            for(Direction dir:Direction.values()){
                BlockPos q=p.relative(dir);
                if(foliage.contains(q)&&!distance.containsKey(q)){distance.put(q,d+1);queue.addLast(q);}
            }
        }
        BlockState wood=NorthernBiomes.LOG.get().defaultBlockState(),leaf=NorthernBiomes.LEAVES.get().defaultBlockState();
        BlockState bark=NorthernBiomes.WOOD.get().defaultBlockState();
        for(var e:logs.entrySet()){
            BlockPos p=e.getKey();Direction.Axis axis=e.getValue();
            // Hide cut end grain on terminal boughs and trunk tips, while
            // keeping continuous interior logs available for normal harvesting.
            boolean exposed=false;
            for(Direction dir:Direction.values()){
                if(dir.getAxis()!=axis)continue;
                BlockPos end=p.relative(dir);
                if(!logs.containsKey(end)&&!distance.containsKey(end)
                        &&(level.getBlockState(end).isAir()||level.getBlockState(end).canBeReplaced())){exposed=true;break;}
            }
            level.setBlock(p,(exposed?bark:wood).setValue(RotatedPillarBlock.AXIS,axis),2);
        }
        for(BlockPos p:foliage){Integer d=distance.get(p);if(d!=null)level.setBlock(p,leaf.setValue(LeavesBlock.DISTANCE,d),2);}
        return true;
    }

    private static void branch(Map<BlockPos,Direction.Axis> logs,Set<BlockPos> foliage,BlockPos start,double angle,double length,double droop,boolean giant,int style,double fraction,RandomSource random){
        double dx=Math.cos(angle),dz=Math.sin(angle);
        BlockPos previous=start,forkAnchor=start;
        int steps=Math.max(2,(int)Math.ceil(length*1.7));
        for(int i=1;i<=steps;i++){
            double t=(double)i/steps;
            // Bough profile: a small upward shoulder, then a soft downturned end.
            int y=(int)Math.round(.55*Math.sin(t*Math.PI)-droop*t*t);
            BlockPos target=start.offset((int)Math.round(dx*length*t),y,(int)Math.round(dz*length*t));
            if(!target.equals(previous)){
                if(t<(giant?.84:.68))connect(logs,previous,target);previous=target;
            }
            if(t<=.62)forkAnchor=target;
            if(t<.16)continue;
            double fullness=(giant?1.48:1.18)+(giant?.44:.30)*fraction;
            double bulb=fullness*(.63+.42*Math.sin(Math.PI*t));
            double ry=.98+(giant?.26:.18)*fraction;
            if(i%2==0||i==steps){
                // Clustered needles surround the branch and spill downward near its end.
                lobe(foliage,target.above(i==steps?0:1),angle,bulb,bulb*.87,ry,random);
                if(giant&&t>.67&&random.nextInt(3)==0)lobe(foliage,target.below(1),angle,bulb*.77,bulb*.76,1.05,random);
            }
        }
        // Irregular forklets create soft scalloped profiles rather than straight arms.
        if(giant&&length>3.7&&random.nextInt(3)==0){
            double side=random.nextBoolean()?1:-1;
            double forkAngle=angle+side*(.57+random.nextDouble()*.44);
            BlockPos forkBase=forkAnchor;
            BlockPos forkEnd=forkBase.offset((int)Math.round(Math.cos(forkAngle)*1.6),-1,(int)Math.round(Math.sin(forkAngle)*1.6));
            connect(logs,forkBase,forkEnd);
            lobe(foliage,forkEnd, forkAngle,1.35,1.0,1.0,random);
        }
        lobe(foliage,previous,angle,giant?1.55:1.2,giant?1.22:1.1,giant?1.15:1.0,random);
    }

    private static void connect(Map<BlockPos,Direction.Axis> logs, BlockPos from,BlockPos to){
        BlockPos p=from;
        while(p.getX()!=to.getX()){p=p.offset(Integer.signum(to.getX()-p.getX()),0,0);logs.putIfAbsent(p,Direction.Axis.X);}
        while(p.getZ()!=to.getZ()){p=p.offset(0,0,Integer.signum(to.getZ()-p.getZ()));logs.putIfAbsent(p,Direction.Axis.Z);}
        while(p.getY()!=to.getY()){p=p.offset(0,Integer.signum(to.getY()-p.getY()),0);logs.putIfAbsent(p,Direction.Axis.Y);}
    }

    private static void lobe(Set<BlockPos> foliage,BlockPos p,double angle,double along,double across,double vertical,RandomSource random){
        int r=(int)Math.ceil(Math.max(along,across));int h=(int)Math.ceil(vertical);
        double c=Math.cos(angle),s=Math.sin(angle);
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)for(int y=-h;y<=h;y++){
            double a=(x*c+z*s)/along,b=(-x*s+z*c)/across,v=y/vertical;
            double d=a*a+b*b+v*v;
            if(d<=.61 || (d<=1.10 && random.nextFloat()<(d<.94?.84F:.28F)))foliage.add(p.offset(x,y,z));
        }
    }
    private static boolean soil(WorldGenLevel level,BlockPos p){return level.getBlockState(p).is(BlockTags.DIRT) || level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK);}
    private static boolean replaceable(WorldGenLevel level,BlockPos p){
        BlockState s=level.getBlockState(p);
        return s.getFluidState().isEmpty() && (s.isAir() || s.is(BlockTags.LEAVES) || s.is(NorthernBiomes.SAPLING.get()) || s.is(NorthernBiomes.FROZEN_SAPLING.get()) || s.is(NorthernBiomes.SHRUB.get()) || s.is(NorthernBiomes.GRASS.get()) || s.canBeReplaced());
    }
}
