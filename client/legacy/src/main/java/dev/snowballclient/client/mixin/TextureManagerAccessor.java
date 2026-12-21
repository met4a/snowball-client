package dev.snowballclient.client.mixin;

import net.minecraft.client.texture.Texture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Lets the main menu forget a skin download that failed. The game keeps a failed download registered and
 * answers every later request for it as if it had arrived, so asking again would never download it again.
 */
@Mixin(TextureManager.class)
public interface TextureManagerAccessor {
	@Accessor("textures")
	Map<Identifier, Texture> snowball$textures();
}
