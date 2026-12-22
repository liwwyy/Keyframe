package org.polyfrost.keyframe.mixin;

import org.jspecify.annotations.Nullable;
//? if 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.packet.c2s.play.CloseInventoryMenuC2SPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.CloseInventoryMenuS2CPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import org.polyfrost.keyframe.playback.Keyframe;
import org.polyfrost.keyframe.playback.PacketTap;
import org.polyfrost.keyframe.playback.ScreenReplay;
import org.polyfrost.keyframe.recording.Highlights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class Mixin_ClientPlayNetworkHandler_Core {
	@Unique
	private static final int HURT_EVENT = 2;

	@Unique
	private static final byte ACTION_BAR = 2;

	@Shadow
	private ClientLevel world;

	@Shadow
	private Minecraft minecraft;

	@Inject(method = "sendPacket", at = @At("HEAD"))
	private void keyframe$recordSwallowedMenuClose(Packet<?> packet, CallbackInfo ci) {
		if (!(packet instanceof CloseInventoryMenuC2SPacket close)) return;
		int id = close.id;
		LocalPlayer player = this.minecraft.player;
		if (player != null && player.containerMenu.networkId != id) PacketTap.local(new CloseInventoryMenuS2CPacket(id));
	}

	@ModifyExpressionValue(method = "handleCustomPayload", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;"))
	private @Nullable Screen keyframe$tradeOffersForPreview(@Nullable Screen screen) {
		return Keyframe.INSTANCE.getPreviewing() ? ScreenReplay.INSTANCE.getPreviewed() : screen;
	}

	@Inject(method = "closeWorld", at = @At("HEAD"))
	private void keyframe$resetHighlights(CallbackInfo ci) {
		Highlights.reset();
	}

	@Inject(
		method = "handleEntityEvent",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundEntityEventPacket;getEntity(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;")
	)
	private void keyframe$onDamage(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		Entity entity = packet.getEntity(this.world);
		if (entity != null && packet.getEvent() == HURT_EVENT) Highlights.onDamage(entity.getId());
	}

	@Inject(
		method = "handleChatMessage",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/packet/s2c/play/ChatMessageS2CPacket;getType()B", ordinal = 0)
	)
	private void keyframe$onMessage(ChatMessageS2CPacket packet, CallbackInfo ci) {
		if (packet.getType() != ACTION_BAR) Highlights.onMessage(packet.getMessage().getString());
	}
}
*///?}
