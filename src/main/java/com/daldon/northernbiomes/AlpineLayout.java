package com.daldon.northernbiomes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.HashSet;

/** Deterministic, walkable subsidiary benches and small horizontal ice caves.
 * Only immutable x/z column plans are retained, so chunks never write across
 * boundaries and the terrain planner remains independent of generation order.
 */
final class AlpineLayout {
    interface Terrain {
        double height(int x,int z);
        boolean shelf(int x,int z);
        boolean safeLand(int x,int z,int margin);
        default double offset(int x,int z){return 0;}
    }
    record Trail(double height,double weight,boolean open,boolean clearing){}
    record Cave(int floor,int roof,boolean chamber,boolean edge){}
    record Point(int x,int z,int y){}
    record Route(List<Point> points,int cx,int cz,int y,int radius,double score){}
    record Layout(Map<Long,Trail> trails,Map<Long,Cave> caves,int branches,int caveCount,List<Point> heads,List<Point> mouths,Set<Long> paths,Set<Long> posts,List<Point> destinations){
        static final Layout EMPTY=new Layout(Map.of(),Map.of(),0,0,List.of(),List.of(),Set.of(),Set.of(),List.of());
        boolean path(int x,int z){return paths.contains(key(x,z));}
        boolean post(int x,int z){return posts.contains(key(x,z));}
        Trail trail(int x,int z){return trails.get(key(x,z));}
        Cave cave(int x,int z){return caves.get(key(x,z));}
    }
    private AlpineLayout(){}
    private static long key(int x,int z){long k=((long)x<<32)^(z&0xffffffffL); k^=k>>>33; k*=0xff51afd7ed558ccdL; return k^(k>>>33);}
    private static double clamp(double t){return Math.max(0,Math.min(1,t));}
    private static double smooth(double t){t=clamp(t);return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static int rnd(double n){return (int)Math.round(n);}
    static double surface(Layout layout,double original,int x,int z){
        Trail t=layout==null?null:layout.trail(x,z);
        return t==null?original:mix(original,t.height(),t.weight());
    }
    static Layout plan(long seed,int cx,int cz,int radius,Terrain terrain){
        Random random=new Random(seed^((long)cx<<32)^(cz&0xffffffffL)^0x34ad81L);
        Map<Long,Trail> trails=new HashMap<>();
        List<Route> accepted=new ArrayList<>();
        // Separate destinations around the mountain. Each is a usable,
        // fairly spacious base site joined to the main spiral by a gentle spur.
        double phase=random.nextDouble()*Math.PI*2;
        for(int sector=0;sector<7;sector++){
            Route best=null;
            // Start on the actual spiral. Fan out along the contour to a
            // raised shoulder overlooking the lower side of the shelf.
            int kind=sector%3;
            int riseGoal=kind==0?14:kind==1?21:28;
            for(int attempt=0;attempt<360;attempt++){
                double a=phase+sector*Math.PI*2/7+(random.nextDouble()-.5)*.92;
                double r=radius*(.24+random.nextDouble()*.57);
                int sx=cx+rnd(Math.cos(a)*r),sz=cz+rnd(Math.sin(a)*r);
                if(!terrain.safeLand(sx,sz,16))continue;
                double offset=terrain.offset(sx,sz);
                if(Math.abs(offset)>44)continue;
                // Snap radially to the center line without changing the shelf.
                for(int k=0;k<4&&Math.abs(offset)>1.4;k++){
                    r+=offset;
                    sx=cx+rnd(Math.cos(a)*r);sz=cz+rnd(Math.sin(a)*r);
                    offset=terrain.offset(sx,sz);
                }
                if(Math.abs(offset)>1.9||!terrain.shelf(sx,sz)||!terrain.safeLand(sx,sz,16)||trails.containsKey(key(sx,sz)))continue;
                double turn=a+(random.nextBoolean()?1:-1)*(1.72+random.nextDouble()*.79);
                int length=65+kind*15+random.nextInt(26);
                int ex=sx+rnd(Math.cos(turn)*length),ez=sz+rnd(Math.sin(turn)*length);
                int clearingRadius=(kind==0?11:kind==1?21:15)+random.nextInt(4);
                if(!terrain.safeLand(ex,ez,clearingRadius+24))continue;
                double targetOffset=terrain.offset(ex,ez);
                if(targetOffset<clearingRadius+25||targetOffset>79)continue;
                boolean tooClose=false;
                for(Route old:accepted)if(Math.hypot(old.cx()-ex,old.cz()-ez)<old.radius()+clearingRadius+50){tooClose=true;break;}
                if(tooClose)continue;
                double start=terrain.height(sx,sz);
                double end=terrain.height(ex,ez);
                int ey=rnd(start)+riseGoal+random.nextInt(5)-2;
                if(ey-end<4||ey-end>29||ey-rnd(start)>(length-clearingRadius-5)*.37)continue;
                double padMin=end,padMax=end;
                for(int k=0;k<12;k++){
                    double aa=k*Math.PI/6;
                    double h=terrain.height(ex+rnd(Math.cos(aa)*clearingRadius),ez+rnd(Math.sin(aa)*clearingRadius));
                    padMin=Math.min(padMin,h);padMax=Math.max(padMax,h);
                }
                if(ey-padMin>32||padMax-ey>12)continue;
                double angle=Math.atan2(ez-sz,ex-sx),ux=-Math.sin(angle),uz=Math.cos(angle);
                double amp=3+random.nextDouble()*4,turnPhase=random.nextDouble()*Math.PI*2;
                List<Point> nodes=new ArrayList<>();
                double worst=0,roughness=0;boolean valid=true;
                int prevY=rnd(start);
                int steps=Math.max(2,rnd(Math.hypot(ex-sx,ez-sz)*1.45));
                for(int i=0;i<=steps;i++){
                    double t=i/(double)steps;
                    double wave=Math.sin(t*Math.PI)*(Math.sin(t*2.7*Math.PI+turnPhase)*amp);
                    int x=rnd(mix(sx,ex,t)+ux*wave),z=rnd(mix(sz,ez,t)+uz*wave);
                    if(!nodes.isEmpty()&&nodes.get(nodes.size()-1).x()==x&&nodes.get(nodes.size()-1).z()==z)continue;
                    if(!terrain.safeLand(x,z,9)){valid=false;break;}
                    Trail prior=trails.get(key(x,z));
                    if(prior!=null&&i>8){valid=false;break;}
                    double arrival=Math.max(.35,1-(clearingRadius+4)/Math.hypot(ex-sx,ez-sz));
                    double climb=clamp(t/arrival);
                    double h=mix(start,ey,climb);
                    // Reach the same elevation before entering the flat clearing.
                    h=mix(h,mix(start,ey,smooth(climb)),.22);
                    double orig=terrain.height(x,z);
                    double error=Math.abs(h-orig);
                    worst=Math.max(worst,error);roughness+=error;
                    if(error>31||i>steps*.45&&terrain.offset(x,z)<9){valid=false;break;}
                    int y=rnd(h);
                    if(Math.abs(y-prevY)>1){valid=false;break;}
                    prevY=y;nodes.add(new Point(x,z,y));
                }
                if(!valid||nodes.size()<24)continue;
                // Smaller cut/fill and gentler destinations are preferred.
                double score=worst*1.1+roughness/nodes.size()*1.8+(padMax-padMin)*.45;
                if(best==null||score<best.score())best=new Route(List.copyOf(nodes),ex,ez,ey,clearingRadius,score);
                if(attempt>=140)break;
            }
            if(best!=null){
                accepted.add(best);
                stampTrail(trails,best,terrain);
                stampClearing(trails,best,terrain);
                // Keep the intended grade through the transition to the pad.
                for(Point point:best.points()){
                    for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                        int x=point.x()+i,z=point.z()+j;
                        double grade=point.y();
                        trails.put(key(x,z),new Trail(grade,1,true,false));
                    }
                }
                for(Point point:best.points())trails.put(key(point.x(),point.z()),new Trail(point.y(),1,true,false));
            }
        }
        Map<Long,Cave> caves=new HashMap<>();
        List<Point> mouths=new ArrayList<>();
        int count=chooseCaves(cx,cz,radius,random,terrain,trails,caves,mouths);
        // Surface detail only. No extra random calls, cuts or fills.
        Set<Long> paths=new HashSet<>(),posts=new HashSet<>();
        for(Route route:accepted){
            for(Point p:route.points()){
                if(Math.hypot(p.x()-route.cx(),p.z()-route.cz())>route.radius()*.72)
                    brush(paths,p.x(),p.z());
            }
            Point head=route.points().get(0);
            Point next=route.points().get(5);
            posts.add(key(head.x()+3*Integer.signum(next.z()-head.z()),head.z()-3*Integer.signum(next.x()-head.x())));
        }
        for(Point mouth:mouths)connect(terrain,mouth,paths,posts);
        return new Layout(java.util.Collections.unmodifiableMap(trails),java.util.Collections.unmodifiableMap(caves),accepted.size(),count,
                accepted.stream().map(route->route.points().get(0)).toList(),List.copyOf(mouths),java.util.Collections.unmodifiableSet(paths),java.util.Collections.unmodifiableSet(posts),
                accepted.stream().map(r->new Point(r.cx(),r.cz(),r.y())).toList());
    }
    private static void brush(Set<Long> paths,int x,int z){
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)paths.add(key(x+i,z+j));
    }
    private static void connect(Terrain terrain,Point start,Set<Long> paths,Set<Long> posts){
        int x=start.x(),z=start.z();
        List<Point> link=new ArrayList<>();
        for(int step=0;step<150;step++){
            double best=Math.abs(terrain.offset(x,z));
            if(best<1.6){
                for(Point p:link)brush(paths,p.x(),p.z());
                int px=x,pz=z;
                if(link.size()>4){
                    Point back=link.get(link.size()-4);
                    px+=Integer.signum(z-back.z())*3;
                    pz-=Integer.signum(x-back.x())*3;
                }else px+=3;
                posts.add(key(px,pz));
                return;
            }
            int nx=x,nz=z;
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                double next=Math.abs(terrain.offset(x+i,z+j));
                if(next<best && terrain.safeLand(x+i,z+j,1)){
                    best=next;nx=x+i;nz=z+j;
                }
            }
            if(nx==x&&nz==z)break;
            link.add(new Point(x,z,0));x=nx;z=nz;
        }
        posts.add(key(start.x()+3,start.z()));
    }
    private static void put(Map<Long,Trail> map,int x,int z,Trail t){
        long k=key(x,z);Trail old=map.get(k);
        if(old==null||t.weight()>old.weight()+.025||t.clearing()&&t.weight()>=old.weight()-.025)map.put(k,t);
    }
    private static void stampTrail(Map<Long,Trail> map,Route route,Terrain terrain){
        List<Point> nodes=route.points();
        for(int i=0;i<nodes.size();i++){
            Point p=nodes.get(i);
            double width=2.55+.45*Math.sin(i*.27);
            double apron=17;
            int edge=(int)Math.ceil(width+apron);
            for(int dx=-edge;dx<=edge;dx++)for(int dz=-edge;dz<=edge;dz++){
                double d=Math.hypot(dx,dz);
                if(d>width+apron)continue;
                int x=p.x()+dx,z=p.z()+dz;
                double w=1-smooth((d-width)/apron);
                if(w<.02)continue;
                Trail prev=map.get(key(x,z));
                if(prev!=null&&w<=prev.weight()+.025)continue;
                if(!terrain.safeLand(x,z,1))continue;
                put(map,x,z,new Trail(p.y(),w,d<=width+1,false));
            }
        }
    }
    private static void stampClearing(Map<Long,Trail> map,Route route,Terrain terrain){
        int r=route.radius(),apron=24;
        for(int dx=-r-apron;dx<=r+apron;dx++)for(int dz=-r-apron;dz<=r+apron;dz++){
            double a=Math.atan2(dz,dx);
            double d=Math.hypot(dx,dz)/(1+.09*Math.sin(3*a+route.cx()*.013)+.07*Math.cos(5*a+route.cz()*.023));
            if(d>r+apron)continue;
            int x=route.cx()+dx,z=route.cz()+dz;
            if(!terrain.safeLand(x,z,1))continue;
            // Flat enough for cabins, with a soft irregular edge and a one-block ripple.
            double y=route.y()+Math.sin(dx*.16+dz*.11)*.38;
            double w=1-smooth((d-r)/apron);
            put(map,x,z,new Trail(y,w,d<r-1,true));
        }
    }
    private static double height(Terrain t,Map<Long,Trail> trail,int x,int z){
        Trail v=trail.get(key(x,z));double h=t.height(x,z);
        return v==null?h:mix(h,v.height(),v.weight());
    }
    private static int chooseCaves(int cx,int cz,int r,Random random,Terrain terrain,Map<Long,Trail> trails,Map<Long,Cave> caves,List<Point> mouths){
        final int[][] directions={{1,0},{-1,0},{0,1},{0,-1}};
        List<int[]> sites=new ArrayList<>();
        for(int a=0;a<120;a++)for(double q=.24;q<.83;q+=.0125){
            double angle=a*Math.PI*2/120;
            int x=cx+rnd(Math.cos(angle)*r*q),z=cz+rnd(Math.sin(angle)*r*q);
            sites.add(new int[]{x,z});
        }
        java.util.Collections.shuffle(sites,random);
        List<int[]> chosen=new ArrayList<>();
        int desired=1+random.nextInt(2);
        // Only horizontal mouths adjacent to a walkable shelf are permitted.
        for(int[] s:sites){
            if(chosen.size()>=desired)break;
            int x=s[0],z=s[1];
            if(!terrain.safeLand(x,z,32)||(!terrain.shelf(x,z)&&!trails.containsKey(key(x,z))))continue;
            Trail here=trails.get(key(x,z));
            // Do not open a cave in the middle of a planned house clearing.
            if(here!=null&&here.open())continue;
            boolean far=true;
            for(int[] c:chosen)if(Math.hypot(x-c[0],z-c[1])<110){far=false;break;}
            if(!far)continue;
            int y=rnd(height(terrain,trails,x,z));
            for(int[] dir:directions){
                int dx=dir[0],dz=dir[1],px=-dz,pz=dx;
                double front=height(terrain,trails,x-dx*4,z-dz*4);
                if(Math.abs(front-y)>2.0)continue;
                if(Math.abs(height(terrain,trails,x+px*2,z+pz*2)-y)>2.5
                        ||Math.abs(height(terrain,trails,x-px*2,z-pz*2)-y)>2.5)continue;
                // Find an immediate cliff rise and enough rock cover deeper in.
                if(height(terrain,trails,x+dx*8,z+dz*8)<y+6||height(terrain,trails,x+dx*18,z+dz*18)<y+10)continue;
                Map<Long,Cave> candidate=new HashMap<>();boolean ok=true;
                int length=20+random.nextInt(7);
                double chamberR=4.5+random.nextDouble()*1.8;
                for(int f=0;f<=length&&ok;f++){
                    double bulge=Math.sin(clamp((f-5)/(double)(length-5))*Math.PI);
                    double width=2.1+chamberR*bulge;
                    if(f>length-5)width*=Math.max(.38,(length-f+1)/6.0);
                    for(int cross=-(int)Math.ceil(width);cross<=(int)Math.ceil(width);cross++){
                        double a=Math.abs(cross)/width;
                        if(a>1)continue;
                        int xx=x+dx*f+px*cross,zz=z+dz*f+pz*cross;
                        if(!terrain.safeLand(xx,zz,3)){ok=false;break;}
                        Trail under=trails.get(key(xx,zz));
                        if(under!=null&&under.open()&&f>3){ok=false;break;}
                        int floor=y+(f>length/2?1:0)+(a>.90?1:0);
                        int ceiling=floor+Math.max(3,rnd((4.5+2.6*bulge)*Math.sqrt(Math.max(.35,1-a*a))));
                        if(f>=7&&height(terrain,trails,xx,zz)<ceiling+2){ok=false;break;}
                        candidate.put(key(xx,zz),new Cave(floor,ceiling,f>=7,a>.76||f>=length-2));
                    }
                }
                if(!ok||candidate.size()<80)continue;
                mouths.add(new Point(x,z,y));caves.putAll(candidate);chosen.add(new int[]{x,z});break;
            }
        }
        return chosen.size();
    }
}
