package net.minecraftforge.fml.relauncher;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * <b>Porting note:</b> local shim for the removed {@code @SideOnly} annotation. Kept for compile compatibility with
 * not-yet-ported BuildCraft code; not processed by NeoForge. New code should use
 * {@code net.neoforged.api.distmarker.OnlyIn}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.FIELD, ElementType.METHOD, ElementType.CONSTRUCTOR })
public @interface SideOnly {
    Side value();
}
