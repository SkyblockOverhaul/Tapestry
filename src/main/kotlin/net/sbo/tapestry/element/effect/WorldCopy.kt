package net.sbo.tapestry.element.effect

import com.mojang.blaze3d.framegraph.FrameGraphBuilder
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.resource.ResourceHandle
import com.mojang.blaze3d.systems.RenderSystem
//#if MC > 26.2
//$$ import com.mojang.renderpearl.api.GpuFormat
//$$ import com.mojang.renderpearl.api.textures.FilterMode
//#else
import com.mojang.blaze3d.GpuFormat
import com.mojang.blaze3d.textures.FilterMode
//#endif
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.renderer.PostChain
import net.minecraft.resources.Identifier
import net.sbo.tapestry.mixin.hud.GameRendererAccessor

/**
 * One small blurred copy of the world for every frame that wants it. Without such a frame nothing is drawn. The copy is taken right before
 * the GUI draws, so it never contains the HUD.
 * @param shrink How many times smaller than the screen it is.
 */
internal class WorldCopy(name: String, private val shrink: Int) {
    private val world = Identifier.parse("tapestry:world")
    private val targets = setOf(PostChain.MAIN_TARGET_ID, world)
    //#if MC >= 26.4
    //$$ private val effect = Identifier.parse("tapestry:${name}_triangle")
    //#else
    private val effect = Identifier.parse("tapestry:$name")
    //#endif
    private var copy: TextureTarget? = null
    private var setup = TextureSetup.noTexture()
    private var wanted = false

    private inner class Targets(private var small: ResourceHandle<RenderTarget>, private var full: ResourceHandle<RenderTarget>) : PostChain.TargetBundle {
        override fun get(id: Identifier): ResourceHandle<RenderTarget>? = when (id) { PostChain.MAIN_TARGET_ID -> small; world -> full; else -> null }

        override fun replace(id: Identifier, handle: ResourceHandle<RenderTarget>) {
            if (id == world) full = handle else small = handle
        }
    }

    private fun chain() = Minecraft.getInstance().shaderManager.getPostChain(effect, targets)

    /** The picture the GUI of this frame can use, or null while the effect does not load. */
    fun texture(): TextureSetup? {
        if (wanted) return setup
        if (chain() == null) return null
        val window = Minecraft.getInstance().window
        val width = (window.width / shrink).coerceAtLeast(1)
        val height = (window.height / shrink).coerceAtLeast(1)
        val old = copy
        if (old == null || old.width != width || old.height != height) {
            old?.destroyBuffers()
            //#if MC > 26.2
            //$$ val next = TextureTarget("Tapestry world blur", width, height, GpuFormat.RGBA8_UNORM, null)
            //#else
            val next = TextureTarget("Tapestry world blur", width, height, false, GpuFormat.RGBA8_UNORM)
            //#endif
            copy = next
            setup = TextureSetup.singleTexture(requireNotNull(next.colorTextureView), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
        }
        wanted = true
        return setup
    }

    /** Runs once per frame between the world and the GUI. */
    fun render() {
        if (!wanted) return
        wanted = false
        val small = copy ?: return
        val chain = chain() ?: return
        val renderer = Minecraft.getInstance().gameRenderer
        val frame = FrameGraphBuilder()
        val bundle = Targets(frame.importExternal("tapestry blur", small), frame.importExternal("tapestry world", renderer.mainRenderTarget()))
        chain.addToFrame(frame, small.width, small.height, bundle)
        frame.execute((renderer as GameRendererAccessor).`tapestry$pool`())
    }
}
