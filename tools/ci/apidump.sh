#!/usr/bin/env bash
# Temporary: prints signatures of the mapped 1.21.11 classes the mod hooks into.
mc=""
for j in $(find .gradle "$HOME/.gradle/caches/fabric-loom" -name '*.jar' 2>/dev/null); do
  if unzip -l "$j" 2>/dev/null | grep -q 'net/minecraft/client/render/GameRenderer.class'; then mc="$j"; break; fi
done
echo "MC JAR: $mc"
cp=$(find .gradle "$HOME/.gradle/caches" -name '*.jar' \( -path '*remapped*' -o -path '*fabric*' -o -name 'minecraft*' \) 2>/dev/null | tr '\n' ':')
cp="$mc:$cp"
dump() { echo "@@CLASS $1"; javap -cp "$cp" $2 "$1" 2>&1 | grep -vE '^Compiled from'; }
for c in net.minecraft.client.render.GameRenderer net.minecraft.client.gl.Framebuffer net.minecraft.entity.decoration.MannequinEntity \
  net.minecraft.entity.PlayerLikeEntity net.minecraft.component.type.ProfileComponent net.minecraft.client.render.Camera; do dump $c -p; done
for c in com.mojang.blaze3d.systems.RenderSystem com.mojang.blaze3d.systems.GpuDevice com.mojang.blaze3d.systems.CommandEncoder \
  com.mojang.blaze3d.systems.RenderPass com.mojang.blaze3d.textures.GpuTexture com.mojang.blaze3d.textures.GpuTextureView \
  com.mojang.blaze3d.buffers.GpuBuffer 'com.mojang.blaze3d.buffers.Std140Builder' 'com.mojang.blaze3d.pipeline.RenderPipeline$Builder' \
  net.minecraft.client.gl.GpuSampler net.minecraft.client.gl.SamplerCache net.minecraft.text.StyleSpriteSource \
  net.minecraft.client.render.RenderLayers \
  net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext \
  net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext \
  net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext net.fabricmc.fabric.api.client.gametest.v1.context.TestClientWorldContext; do dump "$c" -public; done
echo "@@CLASS members"
for c in net.minecraft.entity.Entity net.minecraft.entity.LivingEntity net.minecraft.entity.EntityType net.minecraft.server.integrated.IntegratedServer \
  net.minecraft.client.MinecraftClient net.minecraft.client.gl.RenderPipelines net.minecraft.text.Style; do
  echo "@@MEMBERS $c"
  javap -cp "$cp" -public "$c" | grep -E ' (jump|setJumping|travel|setMovementSpeed|equipStack|refreshPositionAndAngles|setPosition|setVelocity|isOnGround|setHeadYaw|setBodyYaw|setYaw|setPitch|addCommandTag|getCommandTags|setInvulnerable|requestTeleport|discard|move|setComponent|setStepHeight|setCustomName|setCustomNameVisible|isRemoved|MANNEQUIN|create|isRemote|getServer|isInSingleplayer|isIntegratedServerRunning|getFramebuffer|ENTITY_OUTLINE_BLIT|POST_EFFECT_PROCESSOR_SNIPPET|GUI_TEXTURED|register|withFont|horizontalCollision|getEntityWorld|getWorld|sidewaysSpeed|forwardSpeed|knockbackVelocity)[ (;]' 
done
echo "@@BYTECODE Framebuffer.drawBlit"
javap -cp "$cp" -p -c net.minecraft.client.gl.Framebuffer | awk '/void drawBlit\(/{f=1} f{print} f&&/return$/{exit}'
echo "@@BYTECODE MannequinEntity ctor+tick"
javap -cp "$cp" -p -c net.minecraft.entity.decoration.MannequinEntity | grep -E '^  [a-zA-Z].*\(|invoke' | head -80
echo "@@SHADERS"
unzip -l "$mc" | grep -E 'shaders/(core/screenquad|core/blit|post/blit)' 
for s in assets/minecraft/shaders/core/screenquad.vsh; do echo "--- $s"; unzip -p "$mc" "$s"; done
true
