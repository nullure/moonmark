package lunarid;

import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class AuthTest {
    public static void main(String[] args) throws Exception {
        KeyGenerator generator=KeyGenerator.getInstance("AES"); generator.init(128); SecretKey key=generator.generateKey();
        byte[] nonce=new byte[12]; new java.security.SecureRandom().nextBytes(nonce);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,nonce));
        byte[] ciphertext=c.doFinal("test-token".getBytes(StandardCharsets.UTF_8)); byte[] data=new byte[nonce.length+ciphertext.length];
        System.arraycopy(nonce,0,data,0,nonce.length); System.arraycopy(ciphertext,0,data,nonce.length,ciphertext.length);
        if(!"test-token".equals(LunarId.decryptJwt(key,data)))throw new AssertionError("encrypted auth response");
        data[data.length-1]^=1;
        try { LunarId.decryptJwt(key,data); throw new AssertionError("tampering accepted"); } catch(javax.crypto.AEADBadTagException expected) { }
        System.out.println("Authentication decryption checks passed");
    }
}
