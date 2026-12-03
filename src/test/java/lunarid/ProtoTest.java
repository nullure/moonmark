package lunarid;

import java.util.Arrays;
import java.util.UUID;

public final class ProtoTest {
    public static void main(String[] args) {
        UUID id=UUID.fromString("12345678-1234-5678-abcd-123456789abc");
        if (!id.equals(Proto.readUuid(Proto.uuid(id).data()))) throw new AssertionError("UUID round trip");
        byte[] body={1,2,3};
        Proto.Reader r=new Proto.Reader(new Proto().text(1,"42").bytes(2,body).data());
        if(!r.next() || r.field()!=1 || !Arrays.equals(r.bytes(),new byte[]{52,50})) throw new AssertionError("request id");
        if(!r.next() || r.field()!=2 || !Arrays.equals(r.bytes(),body) || r.next()) throw new AssertionError("message bytes");
        byte[] expected={10,18,9,0x78,0x56,0x34,0x12,0x78,0x56,0x34,0x12,17,(byte)0xbc,(byte)0x9a,0x78,0x56,0x34,0x12,(byte)0xcd,(byte)0xab};
        if(!Arrays.equals(expected,new Proto().msg(1,Proto.uuid(id)).data())) throw new AssertionError("Lunar lookup request encoding");
        try { new Proto.Reader(new byte[]{10,5,1}).bytes(); throw new AssertionError("truncated input accepted"); }
        catch (IllegalArgumentException expectedError) { }
        System.out.println("Protocol checks passed");
    }
}
