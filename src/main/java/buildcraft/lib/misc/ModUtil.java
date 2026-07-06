package buildcraft.lib.misc;

import javax.annotation.Nullable;

import net.neoforged.fml.ModList;

public class ModUtil {

    @Nullable
    public static String getNameOfMod(String domain) {
        return ModList.get().getModContainerById(domain)
            .map(container -> container.getModInfo().getDisplayName())
            .orElse(null);
    }
}
