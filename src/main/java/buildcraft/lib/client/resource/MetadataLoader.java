package buildcraft.lib.client.resource;

import java.io.IOException;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import buildcraft.api.core.BCLog;

/** Porting note: 1.12's {@code IResource#getMetadata(String)} plus a globally-registered
 * {@code MetadataSerializer} is gone entirely - {@code MetadataSectionType<T>} ({@link DataMetadataSection#TYPE})
 * is now a self-contained descriptor passed directly to {@code Resource#metadata()}'s
 * {@code ResourceMetadata#getSection(...)}, with no registration step needed at all. {@code ResourceManager} also
 * no longer throws {@code FileNotFoundException} for "not found" - {@code getResourceStack(...)} (the modern
 * {@code getAllResources(...)}) just returns an empty list, and {@code Resource} itself isn't closeable (only the
 * {@code InputStream} from {@code Resource#open()} is, and this class never opens one). */
public class MetadataLoader {

    /** @param samePack If true, then only the data in the same resource pack will be returned. */
    @Nullable
    public static DataMetadataSection getData(Identifier location, boolean samePack) {
        ResourceManager resManager = Minecraft.getInstance().getResourceManager();
        List<Resource> resources = resManager.getResourceStack(location);
        DataMetadataSection section = null;
        for (Resource resource : resources) {
            try {
                section = resource.metadata().getSection(DataMetadataSection.TYPE).orElse(null);
            } catch (IOException e) {
                BCLog.logger.warn("[lib.resource] Failed to read metadata for {}", location, e);
                section = null;
            }
            if (section != null || samePack) {
                break;
            }
        }
        return section;
    }
}
