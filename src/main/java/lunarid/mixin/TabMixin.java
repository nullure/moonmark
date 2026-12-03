package lunarid.mixin;

import lunarid.LunarId;
import net.minecraft.client.Minecraft;
import net.minecraft.unmapped.C_22168528;
import net.minecraft.unmapped.C_23014920;
import net.minecraft.unmapped.C_29058632;
import net.minecraft.unmapped.C_37925375;
import net.minecraft.unmapped.C_97147141;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.unmapped.C_16311865", remap = false)
public abstract class TabMixin {
    @Unique private static final String LUNARID_MARKER = "\u00a70\u00a70  \u00a7r";
    @Unique private static final C_22168528 LUNARID_LOGO = new C_22168528("lunar_identifier", "textures/logo.png");
    @Unique private static final C_22168528 LUNARID_PLUS = new C_22168528("lunar_identifier", "textures/plus.png");
    @Unique private LunarId.Logo lunarid$current;

    @Inject(method = "m_63541474", at = @At("RETURN"), cancellable = true, remap = false)
    private void lunarid$mark(C_97147141 player, CallbackInfoReturnable<String> cir) {
        lunarid$current = player == null ? null : LunarId.logo(player.m_15269411().getId());
        if (lunarid$current != null) cir.setReturnValue(LUNARID_MARKER + cir.getReturnValue());
    }

    @Redirect(method = "m_35336664", at = @At(value = "INVOKE", target = "Lnet/minecraft/unmapped/C_23014920;m_27673420(Ljava/lang/String;FFI)I"), remap = false)
    private int lunarid$drawLogo(C_23014920 font, String text, float x, float y, int color) {
        int index=text.indexOf(LUNARID_MARKER);
        if(index < 0 || lunarid$current == null) return font.m_27673420(text,x,y,color);
        LunarId.Logo logo=lunarid$current;
        C_37925375.m_94088189();
        C_37925375.m_55656894(770,771,1,0);
        lunarid$tint(logo.color);
        Minecraft.m_20213497().m_65924382().m_69671809(LUNARID_LOGO);
        C_29058632.m_83816474((int)x,(int)y,0,0,16,16,8,8,16,16);
        if(logo.plusColor != 0) {
            lunarid$tint(logo.plusColor);
            Minecraft.m_20213497().m_65924382().m_69671809(LUNARID_PLUS);
            C_29058632.m_83816474((int)x+5,(int)y+1,0,0,64,64,3,3,64,64);
        }
        C_37925375.m_64365553(1,1,1,1);
        String name=text.substring(0,index)+text.substring(index+LUNARID_MARKER.length());
        return font.m_27673420(name,x+8,y,color);
    }

    @Unique private static void lunarid$tint(int rgb) { C_37925375.m_64365553(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1); }
}
