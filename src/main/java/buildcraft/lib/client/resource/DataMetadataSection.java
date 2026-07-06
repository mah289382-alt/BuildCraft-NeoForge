package buildcraft.lib.client.resource;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;

import net.minecraft.server.packs.metadata.MetadataSectionType;

/** Generic metadata section, containing any types of data. */
public class DataMetadataSection {
    public static final String SECTION_NAME = "buildcraft_data";

    public final JsonObject data;

    public DataMetadataSection(JsonObject data) {
        this.data = data;
    }

    // Codec that round-trips through raw JSON: decodes any JSON object at the section key into DataMetadataSection.
    public static final Codec<DataMetadataSection> CODEC = Codec.PASSTHROUGH.xmap(
        dynamic -> new DataMetadataSection(
            dynamic.convert(JsonOps.INSTANCE).getValue() instanceof JsonObject obj ? obj : new JsonObject()
        ),
        section -> new com.mojang.serialization.Dynamic<>(JsonOps.INSTANCE, section.data)
    );

    public static final MetadataSectionType<DataMetadataSection> TYPE =
        new MetadataSectionType<>(SECTION_NAME, CODEC);
}
