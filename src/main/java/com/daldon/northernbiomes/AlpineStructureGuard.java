package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.tags.StructureTags;
import net.minecraft.core.registries.Registries;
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
        List<BoundingBox> result=new ArrayList<>();
        var villages=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(StructureTags.VILLAGE);
        // Structure references exist before features. Look around the current
        // chunk so every neighboring column has the same 48-block ramp buffer.
        for(int i=cx-3;i<=cx+3;i++)for(int j=cz-3;j<=cz+3;j++){
            if(!level.hasChunk(i,j))continue;
            ChunkAccess c=level.getChunk(i,j,ChunkStatus.STRUCTURE_REFERENCES,false);
            if(c==null)continue;
            for(var entry:c.getAllStarts().entrySet()){
                if(villages.isEmpty()||villages.get().stream().noneMatch(h->h.value()==entry.getKey()))
                    starts.add(entry.getValue());
            }
            // Village bounds can extend beyond the region containing their start.
            // Use the same referenced footprint on BOTH sides of that boundary.
            // References cover every intersected chunk. A missing row outside
            // this window is at least 49 blocks away, beyond the 48-block ramp.
            for(var ref:c.getAllReferences().entrySet()){
                if(ref.getValue().isEmpty())continue;
                if(villages.isPresent()&&villages.get().stream().anyMatch(h->h.value()==ref.getKey())){
                    result.add(new BoundingBox(i*16,0,j*16,i*16+15,0,j*16+15));
                    continue;
                }
                for(long packed:ref.getValue()){
                    ChunkPos from=new ChunkPos(packed);
                    if(!level.hasChunk(from.x,from.z))continue;
                    ChunkAccess startChunk=level.getChunk(from.x,from.z,ChunkStatus.STRUCTURE_STARTS,false);
                    if(startChunk==null)continue;
                    StructureStart start=startChunk.getStartForStructure(ref.getKey());
                    if(start!=null)starts.add(start);
                }
            }
        }
        for(StructureStart start:starts){
            if(!start.isValid()||start.getStructure().step()!=net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES)continue;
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
        if(boxes.isEmpty())return 1;
        int nearest=48*48;
        for(BoundingBox b:boxes){
            int dx=Math.max(0,Math.max(b.minX()-x,x-b.maxX()));
            int dz=Math.max(0,Math.max(b.minZ()-z,z-b.maxZ()));
            nearest=Math.min(nearest,dx*dx+dz*dz);
            if(nearest<=100)return 0;
        }
        if(nearest>=48*48)return 1;
        double t=(Math.sqrt(nearest)-10)/38.0;
        return t*t*(3-2*t);
    }
}
