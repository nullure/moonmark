package lunarid;

import com.mojang.authlib.GameProfile;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.unmapped.C_87604186;

public final class LunarId implements ClientModInitializer {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    private static final ScheduledExecutorService WORK = Executors.newSingleThreadScheduledExecutor(r -> { Thread t=new Thread(r,"Lunar identifier"); t.setDaemon(true); return t; });
    private static final Set<UUID> QUEUE=ConcurrentHashMap.newKeySet();
    private static final Map<UUID,Long> CHECKED=new ConcurrentHashMap<>();
    private static final Map<UUID,Logo> FOUND=new ConcurrentHashMap<>();
    private static final Map<String,String> PENDING=new ConcurrentHashMap<>();
    private static final AtomicInteger IDS=new AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicBoolean TAB_SEEN=new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile WebSocket socket;
    private static volatile UUID account;
    private static final String COSMETIC="lunarclient.websocket.cosmetic.v2.CosmeticService";
    private static final String VERSION="v2.23.27-2649";
    private static final String COMMIT="5231ec8d31f220a33a31765d3a9e405ac78dea06";

    @Override public void onInitializeClient() { WORK.execute(LunarId::run); }
    public static boolean isLunar(UUID id) {
        if(TAB_SEEN.compareAndSet(false,true))System.out.println("[Lunar Identifier] tab hook active");
        if(id==null)return false;
        long now=System.currentTimeMillis(); Long checked=CHECKED.get(id);
        if(checked==null || now-checked>600_000) { CHECKED.put(id,now); QUEUE.add(id); }
        Logo found=FOUND.get(id); return found!=null && now-found.received<600_000;
    }
    public static Logo logo(UUID id) { return isLunar(id) ? FOUND.get(id) : null; }
    public static final class Logo {
        public final int color, plusColor;
        final long received;
        Logo(int color,int plusColor) { this.color=color; this.plusColor=plusColor; this.received=System.currentTimeMillis(); }
    }
    private static C_87604186 session() { return Minecraft.m_20213497().m_69521290(); }
    private static void run() {
        while(!Thread.currentThread().isInterrupted()) {
            try {
                C_87604186 s=session(); GameProfile profile=s.m_57854410();
                if(profile==null || profile.getId()==null) { Thread.sleep(5000); continue; }
                String jwt=authenticate(s,profile);
                CompletableFuture<Void> closed=new CompletableFuture<>();
                WebSocket ws=HTTP.newWebSocketBuilder().header("User-Agent","Lunar Client "+VERSION)
                    .buildAsync(URI.create("wss://websocket.lunarclientprod.com/game"),new Listener(data -> receive(data),closed)).get(20,TimeUnit.SECONDS);
                account=profile.getId(); socket=ws; CHECKED.clear(); FOUND.clear(); QUEUE.clear();
                Proto identity=new Proto().msg(1,new Proto().msg(1,Proto.uuid(profile.getId())).text(2,profile.getName())).number(2,2).text(3,jwt);
                Proto game=new Proto().msg(1,new Proto().text(1,"v1_8")).msg(2,new Proto().text(1,"master").text(2,COMMIT).text(3,VERSION));
                sendRaw(ws,new Proto().msg(1,identity).msg(2,new Proto().text(1,"3.3.3")).text(5,System.getProperty("os.name")).text(6,System.getProperty("os.arch")).msg(7,new Proto().text(2,"en_us")).msg(8,game).text(11,System.getProperty("os.version")).data());
                rpc("Login",COSMETIC,new byte[0]);
                long heartbeat=System.currentTimeMillis();
                System.out.println("[Lunar Identifier] connected");
                while(!closed.isDone() && profile.getId().equals(session().m_57854410().getId())) {
                    Thread.sleep(3000);
                    if(!QUEUE.isEmpty()) { ArrayList<UUID> batch=new ArrayList<>(QUEUE); QUEUE.removeAll(batch); Proto q=new Proto(); for(UUID id:batch)q.msg(1,Proto.uuid(id)); System.out.println("[Lunar Identifier] looking up "+batch.size()+" players"); rpc("LoadTabLogos",COSMETIC,q.data()); }
                    if(System.currentTimeMillis()-heartbeat>60_000) { rpc("GameHeartbeat","lunarclient.websocket.heartbeat.v1.HeartbeatService",new byte[0]); heartbeat=System.currentTimeMillis(); }
                }
                ws.abort();
            } catch(Exception e) { System.err.println("[Lunar Identifier] connection failed: "+e.getClass().getSimpleName()+": "+e.getMessage()); }
            finally { socket=null; account=null; PENDING.clear(); CHECKED.clear(); FOUND.clear(); }
            try { Thread.sleep(10_000); } catch(InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }
    private static String authenticate(C_87604186 s, GameProfile profile) throws Exception {
        CompletableFuture<String> jwt=new CompletableFuture<>(); CompletableFuture<Void> closed=new CompletableFuture<>();
        SecretKey[] authKey=new SecretKey[1];
        System.out.println("[Lunar Identifier] opening authenticator");
        WebSocket ws=HTTP.newWebSocketBuilder().header("Accept","application/x-protobuf").header("User-Agent","Lunar Client "+VERSION).header("X-Initiator","GAME_WEBSOCKET")
            .buildAsync(URI.create("wss://authenticator.lunarclientprod.com/game"),new Listener(data -> {
                try { Proto.Reader r=new Proto.Reader(data); while(r.next()) { System.out.println("[Lunar Identifier] authenticator message type "+r.field()); if(r.field()==1) { Proto.Reader c=new Proto.Reader(r.bytes()); byte[] key=null, nonce=null; while(c.next()) { if(c.field()==1)key=c.bytes(); else if(c.field()==2)nonce=c.bytes(); else c.skip(); }
                    if(key==null || nonce==null)throw new IllegalArgumentException("bad auth challenge");
                    PublicKey pk=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(key)); KeyGenerator generator=KeyGenerator.getInstance("AES"); generator.init(128); SecretKey secret=generator.generateKey(); authKey[0]=secret;
                    MessageDigest digest=MessageDigest.getInstance("SHA-1"); digest.update(secret.getEncoded()); digest.update(pk.getEncoded()); String serverId=new BigInteger(digest.digest()).toString(16);
                    Minecraft.m_20213497().m_00670264().joinServer(profile,s.m_50076801(),serverId);
                    Cipher cipher=Cipher.getInstance("RSA"); cipher.init(Cipher.ENCRYPT_MODE,pk); byte[] encryptedSecret=cipher.doFinal(secret.getEncoded()); cipher.init(Cipher.ENCRYPT_MODE,pk);
                    sendRaw(socketForAuth[0],new Proto().msg(2,new Proto().bytes(1,encryptedSecret).bytes(2,cipher.doFinal(nonce))).data());
                } else if(r.field()==2) { Proto.Reader v=new Proto.Reader(r.bytes()); while(v.next()) { if(v.field()==1)jwt.complete(new String(v.bytes(),StandardCharsets.UTF_8)); else if(v.field()==2)jwt.complete(decryptJwt(authKey[0],v.bytes())); else v.skip(); } } else r.skip(); } } catch(Exception e) { jwt.completeExceptionally(e); }
            },closed)).get(20,TimeUnit.SECONDS);
        closed.whenComplete((ignored,error) -> jwt.completeExceptionally(new IllegalStateException("authenticator closed",error)));
        socketForAuth[0]=ws;
        sendRaw(ws,new Proto().msg(1,new Proto().msg(1,new Proto().msg(1,Proto.uuid(profile.getId())).text(2,profile.getName())).text(2,"GAME_WEBSOCKET")).data());
        try { return jwt.get(25,TimeUnit.SECONDS); } finally { ws.abort(); socketForAuth[0]=null; }
    }
    private static final WebSocket[] socketForAuth=new WebSocket[1];
    static String decryptJwt(SecretKey key, byte[] encrypted) throws Exception {
        if(key==null || encrypted.length<28)throw new IllegalArgumentException("invalid encrypted auth response");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,encrypted,0,12));
        return new String(cipher.doFinal(encrypted,12,encrypted.length-12),StandardCharsets.UTF_8);
    }
    private static void rpc(String method,String service,byte[] body) { WebSocket ws=socket; if(ws==null)return; String id=Integer.toString(IDS.incrementAndGet()); PENDING.put(id,method); sendRaw(ws,new Proto().text(1,id).text(2,service).text(3,method).bytes(4,body).data()); }
    private static void sendRaw(WebSocket ws,byte[] data) { ws.sendBinary(ByteBuffer.wrap(data),true); }
    private static void receive(byte[] data) {
        try { Proto.Reader outer=new Proto.Reader(data); while(outer.next()) { if(outer.field()!=1){outer.skip();continue;} Proto.Reader rpc=new Proto.Reader(outer.bytes()); String id=null; byte[] payload=null; while(rpc.next()) { if(rpc.field()==1)id=new String(rpc.bytes(),StandardCharsets.UTF_8); else if(rpc.field()==2)payload=rpc.bytes(); else rpc.skip(); }
            if(id==null || payload==null || !"LoadTabLogos".equals(PENDING.remove(id)))continue;
            int count=0; Proto.Reader list=new Proto.Reader(payload); while(list.next()) { if(list.field()!=1){list.skip();continue;} Proto.Reader item=new Proto.Reader(list.bytes()); UUID player=null; int color=0xffffff,plus=0; while(item.next()) { if(item.field()==1)player=Proto.readUuid(item.bytes()); else if(item.field()==2)color=readColor(item.bytes()); else if(item.field()==3)plus=readColor(item.bytes()); else item.skip(); } if(player!=null){FOUND.put(player,new Logo(color,plus));count++;} } System.out.println("[Lunar Identifier] received "+count+" Lunar logos");
        } } catch(RuntimeException e) { System.err.println("[Lunar Identifier] invalid response: "+e.getMessage()); }
    }
    private static int readColor(byte[] data) { Proto.Reader r=new Proto.Reader(data); while(r.next()) { if(r.field()==1)return (int)r.var(); r.skip(); } return 0; }
    private interface Handler { void accept(byte[] data); }
    private static final class Listener implements WebSocket.Listener {
        final Handler handler; final CompletableFuture<Void> closed; final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        Listener(Handler h,CompletableFuture<Void> c){handler=h;closed=c;}
        @Override public void onOpen(WebSocket ws){ws.request(1);}
        @Override public java.util.concurrent.CompletionStage<?> onBinary(WebSocket ws,ByteBuffer b,boolean last){byte[] part=new byte[b.remaining()];b.get(part);bytes.write(part,0,part.length); if(last){byte[] msg=bytes.toByteArray();bytes.reset();handler.accept(msg);} ws.request(1);return null;}
        @Override public java.util.concurrent.CompletionStage<?> onClose(WebSocket ws,int status,String reason){System.out.println("[Lunar Identifier] websocket closed: "+status+" "+reason);closed.complete(null);return null;}
        @Override public void onError(WebSocket ws,Throwable e){System.err.println("[Lunar Identifier] websocket error: "+e);closed.completeExceptionally(e);}
    }
}
