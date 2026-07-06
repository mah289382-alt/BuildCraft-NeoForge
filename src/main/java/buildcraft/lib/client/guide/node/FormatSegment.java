package buildcraft.lib.client.guide.node;

import java.util.Set;

import net.minecraft.ChatFormatting;

/** A segment of a larger text */
public final class FormatSegment {
    public final String text;
    public final ChatFormatting colour;
    public final Set<ChatFormatting> misc;

    FormatSegment(String text, ChatFormatting colour, Set<ChatFormatting> misc) {
        this.text = text;
        this.colour = colour;
        this.misc = misc;
    }

    public String toFormatString() {
        StringBuilder miscString = new StringBuilder();
        for (ChatFormatting format : misc) {
            miscString.append(format.toString());
        }
        return ChatFormatting.RESET + (colour == null ? "" : colour.toString()) + miscString + text;
    }

    @Override
    public String toString() {
        StringBuilder miscStr = new StringBuilder();
        for (ChatFormatting format : misc) {
            miscStr.append(format.getName());
            miscStr.append(' ');
        }
        return (colour == null ? "" : colour.getName())//
            + miscStr + text;
    }
}
