package com.daldon.northernbiomes;

import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Large seed-aligned mineral lenses in the custom rock massif, not across the whole overworld. */
final class AlpineOreVeins {
    interface Ground {
        boolean inside(int x,int z);
        int height(int x,int z);
    }
    private static final int GRID=26,YGRID=24,REACH=18;
    private AlpineOreVeins(){}
    private static long hash(long seed,int x,int y,int z){
        long h=seed^(x*341873128712L)^(z*132897987541L)^(y*42317861L);
        h^=h>>>33;h*=0xff51afd7ed558ccdL;h^=h>>>33;h*=0xc4ceb9fe1a85ec53L;return h^(h>>>33);
    }
    static boolean place(WorldGenLevel level,long seed,int x0,int z0,int low,int high,List<BoundingBox> protectedAreas,Ground ground){
        // Precompute this chunk's permitted stone column heights.
        int[][] cap=new int[16][16];
        int max=low-1;
        for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++){
            int x=x0+dx,z=z0+dz;
            cap[dx][dz]=ground.inside(x,z)&&AlpineStructureGuard.weight(protectedAreas,x,z)>=.99
                    ?Math.min(high,ground.height(x,z)-5):low-1;
            max=Math.max(max,cap[dx][dz]);
        }
        if(max<low+4)return false;
        int y0=Math.max(level.getMinBuildHeight()+5,low);
        boolean changed=false;
        for(int gx=Math.floorDiv(x0-REACH,GRID);gx<=Math.floorDiv(x0+15+REACH,GRID);gx++)
        for(int gz=Math.floorDiv(z0-REACH,GRID);gz<=Math.floorDiv(z0+15+REACH,GRID);gz++)
        for(int gy=Math.floorDiv(y0-8,YGRID);gy<=Math.floorDiv(max+8,YGRID);gy++){
            Random r=new Random(hash(seed,gx,gy,gz));
            int cx=gx*GRID+r.nextInt(GRID),cz=gz*GRID+r.nextInt(GRID),cy=gy*YGRID+r.nextInt(YGRID);
            if(cx+REACH<x0||cx-REACH>x0+15||cz+REACH<z0||cz-REACH>z0+15||cy<y0-8||cy>max+8)continue;
            int roll=r.nextInt(100);
            Block normal,deepslate;
            int nodes,span;double radius;
            if(roll<47){normal=Blocks.IRON_ORE;deepslate=Blocks.DEEPSLATE_IRON_ORE;nodes=7+r.nextInt(4);span=12+r.nextInt(7);radius=1.7+r.nextDouble()*.65;}
            else if(roll<70){normal=Blocks.COAL_ORE;deepslate=Blocks.DEEPSLATE_COAL_ORE;nodes=6+r.nextInt(4);span=10+r.nextInt(6);radius=1.55+r.nextDouble()*.6;}
            else if(roll<82){normal=Blocks.GOLD_ORE;deepslate=Blocks.DEEPSLATE_GOLD_ORE;nodes=4+r.nextInt(3);span=7+r.nextInt(5);radius=1.35+r.nextDouble()*.4;}
            else if(roll<87){normal=Blocks.DIAMOND_ORE;deepslate=Blocks.DEEPSLATE_DIAMOND_ORE;nodes=3+r.nextInt(2);span=4+r.nextInt(4);radius=1.15+r.nextDouble()*.30;}
            else if(roll<94){normal=Blocks.EMERALD_ORE;deepslate=Blocks.DEEPSLATE_EMERALD_ORE;nodes=3+r.nextInt(2);span=5+r.nextInt(3);radius=1.1+r.nextDouble()*.4;}
            else continue;
            double a=r.nextDouble()*Math.PI*2,v=(r.nextDouble()-.5)*.52;
            double ux=Math.cos(a),uz=Math.sin(a);
            for(int i=0;i<nodes;i++){
                double t=i/(double)(nodes-1)-.5;
                double x=cx+ux*span*t+Math.sin(i*1.65)*1.25,z=cz+uz*span*t+Math.cos(i*1.35)*1.25;
                double y=cy+span*t*v+Math.sin(i*.9)*1.6;
                double rr=radius*(.75+.35*Math.sin((i+1)*Math.PI/(nodes+1)));
                int minX=Math.max(x0,(int)Math.floor(x-rr)),maxX=Math.min(x0+15,(int)Math.ceil(x+rr));
                int minZ=Math.max(z0,(int)Math.floor(z-rr)),maxZ=Math.min(z0+15,(int)Math.ceil(z+rr));
                for(int xx=minX;xx<=maxX;xx++)for(int zz=minZ;zz<=maxZ;zz++){
                    int maxY=Math.min(cap[xx-x0][zz-z0],(int)Math.ceil(y+rr));
                    for(int yy=Math.max(y0,(int)Math.floor(y-rr));yy<=maxY;yy++){
                        double dist=(xx-x)*(xx-x)+(zz-z)*(zz-z)+(yy-y)*(yy-y)*1.22;
                        if(dist>rr*rr||((hash(seed^0x891eL,xx,yy,zz)&15)==0))continue;
                        BlockPos pos=new BlockPos(xx,yy,zz);BlockState old=level.getBlockState(pos);
                        boolean deep=old.is(Blocks.DEEPSLATE)||old.is(Blocks.TUFF)&&yy<0;
                        if(!deep&&!old.is(Blocks.STONE)&&!old.is(Blocks.ANDESITE)&&!old.is(Blocks.DIORITE)&&!old.is(Blocks.GRANITE)&&!old.is(Blocks.TUFF))continue;
                        if(!level.ensureCanWrite(pos))continue;
                        level.setBlock(pos,(deep?deepslate:normal).defaultBlockState(),2);changed=true;
                    }
                }
            }
        }
        return changed;
    }
}
