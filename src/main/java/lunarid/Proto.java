package lunarid;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class Proto {
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    Proto var(long v) { while ((v & ~127L) != 0) { out.write((int)v | 128); v >>>= 7; } out.write((int)v); return this; }
    Proto number(int n, long v) { if (v != 0) { var(n * 8); var(v); } return this; }
    Proto fixed(int n, long v) { if (v != 0) { var(n * 8 + 1); for (int i=0;i<8;i++) out.write((int)(v >>> (i*8))); } return this; }
    Proto bytes(int n, byte[] b) { var(n * 8 + 2); var(b.length); out.write(b, 0, b.length); return this; }
    Proto text(int n, String s) { return bytes(n, s.getBytes(StandardCharsets.UTF_8)); }
    Proto msg(int n, Proto p) { return bytes(n,p.out.toByteArray()); }
    byte[] data() { return out.toByteArray(); }
    static Proto uuid(UUID id) { return new Proto().fixed(1,id.getMostSignificantBits()).fixed(2,id.getLeastSignificantBits()); }
    static final class Reader {
        final byte[] data; int p, tag;
        Reader(byte[] data) { this.data=data; }
        boolean next() { if(p>=data.length)return false; tag=(int)var(); return true; }
        int field() { return tag >>> 3; }
        long var() { long v=0; for(int s=0;s<64;s+=7) { if(p>=data.length)throw new IllegalArgumentException("truncated protobuf"); int b=data[p++] & 255; v|=(long)(b&127)<<s; if((b&128)==0)return v; } throw new IllegalArgumentException("bad protobuf"); }
        long fixed() { if(p+8>data.length)throw new IllegalArgumentException("truncated protobuf"); long v=0; for(int i=0;i<8;i++)v|=(long)(data[p++]&255)<<(i*8); return v; }
        byte[] bytes() { int n=(int)var(); if(n<0 || n>data.length-p)throw new IllegalArgumentException("truncated protobuf"); byte[] b=java.util.Arrays.copyOfRange(data,p,p+n); p+=n; return b; }
        void skip() { switch(tag&7) { case 0: var(); break; case 1: fixed(); break; case 2: bytes(); break; case 5: p+=4; break; default: throw new IllegalArgumentException("bad wire type"); } }
    }
    static UUID readUuid(byte[] b) { Reader r=new Reader(b); long a=0,c=0; while(r.next()) { if(r.field()==1)a=r.fixed(); else if(r.field()==2)c=r.fixed(); else r.skip(); } return new UUID(a,c); }
}
