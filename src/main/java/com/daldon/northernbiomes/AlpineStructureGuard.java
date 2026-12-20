package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Retain native surface terrain under vanilla/modded surface structures. */
final class AlpineStructureGuard {
    private AlpineStructureGuard(){}
    static List<BoundingBox> collect(WorldGenLevel level,int x0,int z0,int sea){
        if(!(level instanceof WorldGenRegion))return List.of();
        int cx=x0>>4,cz=z0>>4;
        Set<StructureStart> starts=new HashSet<>();
        // Structure references exist before features. Look around the current
        // chunk so every neighboring column has the same 48-block ramp buffer.
        for(int i=cx-3;i<=cx+3;i++)for(int j=cz-3;j<=cz+3;j++){
            if(!level.hasChunk(i,j))continue;
            ChunkAccess c=level.getChunk(i,j,ChunkStatus.STRUCTURE_REFERENCES,false);
            if(c==null)continue;
            starts.addAll(c.getAllStarts().values());
            for(var ref:c.getAllReferences().entrySet())for(long packed:ref.getValue()){
                ChunkPos from=new ChunkPos(packed);
                if(!level.hasChunk(from.x,from.z))continue;
                ChunkAccess startChunk=level.getChunk(from.x,from.z,ChunkStatus.STRUCTURE_STARTS,false);
                if(startChunk==null)continue;
                StructureStart start=startChunk.getStartForStructure(ref.getKey());
                if(start!=null)starts.add(start);
            }
        }
        List<BoundingBox> result=new ArrayList<>();
        for(StructureStart start:starts){
            if(!start.isValid())continue;
            BoundingBox b=start.getBoundingBox();
            // Ignore deep underground structures, retain villages, outposts,
            // ruins, etc. in their original context above the natural floor.
            if(b.maxY()<sea-10||b.minY()<sea-36)continue;
            if(b.maxX()<x0-48||b.minX()>x0+15+48||b.maxZ()<z0-48||b.minZ()>z0+15+48)continue;
            result.add(b);
        }
        return result;
    }
    static double weight(List<BoundingBox> boxes,int x,int z){
        double w=1;
        for(BoundingBox b:boxes){
            int dx=Math.max(0,Math.max(b.minX()-x,x-b.maxX()));
            int dz=Math.max(0,Math.max(b.minZ()-z,z-b.maxZ()));
            double d=Math.hypot(dx,dz);
            double t=Math.max(0,Math.min(1,(d-10)/38.0));
            w=Math.min(w,t*t*(3-2*t));
        }
        return w;
    }
}
