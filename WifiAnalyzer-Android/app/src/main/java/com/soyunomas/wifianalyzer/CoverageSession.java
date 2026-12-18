package com.soyunomas.wifianalyzer;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Local binary session format; normalized coordinates are independent of screen size. */
final class CoverageSession {
    private static final int MAGIC=0x4e534d31;
    static final int MAX_POINTS=100;
    final String id, floor, baseline;
    String name, bssid, ssid;
    final long time;
    int radius;
    final ArrayList<Point> points=new ArrayList<>();
    final ArrayList<Point> references=new ArrayList<>();

    static final class Point {
        final float x,y;
        final int dbm,reference;
        int latencyMs,port;
        Point(float x,float y,int dbm,int reference,int latencyMs,int port){
            this.x=x;this.y=y;this.dbm=dbm;this.reference=reference;this.latencyMs=latencyMs;this.port=port;
        }
    }

    CoverageSession(String id,String floor,String baseline,String name,long time,int radius,String bssid,String ssid){
        this.id=id;this.floor=floor;this.baseline=baseline;this.name=name;this.time=time;
        this.radius=radius;this.bssid=bssid;this.ssid=ssid;
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(MAGIC);out.writeUTF(id);out.writeUTF(floor);out.writeUTF(baseline);
        out.writeUTF(name);out.writeLong(time);out.writeByte(radius);out.writeUTF(bssid);out.writeUTF(ssid);
        writePoints(out,points);
        writePoints(out,references);
        out.flush();
    }
    private static void writePoints(DataOutputStream out,List<Point> points)throws IOException{
        out.writeByte(points.size());
        for(Point p:points){
            out.writeFloat(p.x);out.writeFloat(p.y);out.writeByte(p.dbm);out.writeByte(p.reference);
            out.writeInt(p.latencyMs);out.writeShort(p.port);
        }
    }
    static CoverageSession read(DataInputStream in)throws IOException{
        if(in.readInt()!=MAGIC)throw new IOException("Formato no reconocido");
        CoverageSession s=new CoverageSession(in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF(),
            in.readLong(),in.readUnsignedByte(),in.readUTF(),in.readUTF());
        if(s.radius>2)throw new IOException("Sesión inválida");
        readPoints(in,s.points);
        readPoints(in,s.references);
        return s;
    }
    private static void readPoints(DataInputStream in,List<Point> points)throws IOException{
        int count=in.readUnsignedByte();
        if(count>MAX_POINTS)throw new IOException("Sesión inválida");
        for(int i=0;i<count;i++){
            Point p=new Point(in.readFloat(),in.readFloat(),in.readByte(),in.readUnsignedByte(),
                in.readInt(),in.readUnsignedShort());
            if(!(p.x>=0&&p.x<=1&&p.y>=0&&p.y<=1)||p.dbm>=0||p.dbm<=-127||
                    p.reference>MAX_POINTS||p.latencyMs< -1||
                    (p.latencyMs>=0&&p.port!=443&&p.port!=80))throw new IOException("Punto inválido");
            points.add(p);
        }
    }

    static int nearest(float x,float y,float aspect,List<Point> baseline,List<Point> measured){
        // Compare screen-independent distances relative to the shorter side of the plan.
        float sx=Math.max(1,aspect),sy=Math.max(1,1/aspect);
        float best=.055f*.055f;
        boolean[] used=new boolean[MAX_POINTS+1];
        for(Point p:measured)if(p.reference>0&&p.reference<used.length)used[p.reference]=true;
        int result=0;
        for(int i=0;i<baseline.size()&&i<MAX_POINTS;i++){
            if(used[i+1])continue;
            Point p=baseline.get(i);
            float dx=(p.x-x)*sx,dy=(p.y-y)*sy;
            float distance=dx*dx+dy*dy;
            if(distance<best){best=distance;result=i+1;}
        }
        return result;
    }
}
