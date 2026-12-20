package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;


/** Retain native surface terrain under vanilla/modded surface structures. */
final class AlpineStructureGuard {
    private AlpineStructureGuard(){}
    private static final Map<ChunkAccess,List<BoundingBox>> CACHE=
            java.util.Collections.synchronizedMap(new WeakHashMap<>());
    static List<BoundingBox> collect(WorldGenLevel level,int x0,int z0,int sea){
        if(!(level instanceof WorldGenRegion))return List.of();
        int cx=x0>>4,cz=z0>>4;
        ChunkAccess current=level.getChunk(cx,cz);
        var cached=CACHE.get(current);
        if(cached!=null)return cached;
        // Structure references cover the footprint even beyond reach of the
        // start chunk. Distance to their union remains continuous as the
        // window slides. Its outer edge is beyond the end of the ramp.
        List<BoundingBox> result=new ArrayList<>();
        for(int i=cx-6;i<=cx+6;i++)for(int j=cz-6;j<=cz+6;j++){
            if(!level.hasChunk(i,j))continue;
            ChunkAccess c=level.getChunk(i,j,ChunkStatus.STRUCTURE_REFERENCES,false);
            if(c==null)continue;
            for(var ref:c.getAllReferences().entrySet()){
                if(ref.getValue().isEmpty()||ref.getKey().step()!=GenerationStep.Decoration.SURFACE_STRUCTURES)continue;
                result.add(new BoundingBox(i*16,0,j*16,i*16+15,0,j*16+15));
                break;
            }
        }
        var snapshot=List.copyOf(result);
        CACHE.put(current,snapshot);
        return snapshot;
    }
    static double weight(List<BoundingBox> boxes,int x,int z){
        int best=96*96;
        for(BoundingBox b:boxes){
            int dx=Math.max(0,Math.max(b.minX()-x,x-b.maxX()));
            int dz=Math.max(0,Math.max(b.minZ()-z,z-b.maxZ()));
            best=Math.min(best,dx*dx+dz*dz);
            if(best<=16)return 0;
        }
        if(best>=96*96)return 1;
        double t=(Math.sqrt(best)-4)/92;
        return t*t*(3-2*t);
    }
}
