package net.minecraftforge.common.capabilities;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * <b>Porting note:</b> Part of the local {@link Capability} compatibility shim - see {@link Capability} for
 * details. This annotation is no longer processed by anything (Forge's ASM-based capability injection doesn't
 * exist any more), it is kept purely so that existing {@code @CapabilityInject} annotated fields continue to
 * compile unchanged.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.FIELD, ElementType.METHOD })
public @interface CapabilityInject {
    Class<?> value();
}
