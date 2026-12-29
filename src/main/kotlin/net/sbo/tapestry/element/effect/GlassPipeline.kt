package net.sbo.tapestry.element.effect

//#if MC > 26.2
//$$ import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
//#else
import com.mojang.blaze3d.PrimitiveTopology
//#endif
//#if MC >= 26.4
//$$ import com.mojang.blaze3d.pipeline.RenderPipeline
//$$ import net.minecraft.client.gui.GuiPipeline
//$$ import net.minecraft.client.renderer.BindGroupLayouts
//$$ import net.minecraft.client.renderer.pipeline.RenderPipelines
//$$ import net.minecraft.client.renderer.pipeline.variant.GuiRenderPipelineVariant
//#elseif MC > 26.2
//$$ import com.mojang.renderpearl.api.pipeline.RenderPipeline
//$$ import net.minecraft.client.renderer.RenderPipelines
//#else
import com.mojang.blaze3d.pipeline.RenderPipeline
import net.minecraft.client.renderer.RenderPipelines
//#endif
import net.minecraft.resources.Identifier
import net.sbo.weaveui.fabric.render.GuiPipelineRef
import net.sbo.weaveui.fabric.render.GuiPipelines

/** Draws glass with the same quads as a rounded image of WeaveUI. */
internal object GlassPipeline {
    val GLASS: GuiPipelineRef = create()

    private fun id(path: String) = Identifier.fromNamespaceAndPath("tapestry", path)

    private fun create(): GuiPipelineRef {
        //#if MC >= 26.4
        //$$ val pipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        //$$     .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        //$$     .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        //$$     .withColorTargetState(GuiRenderPipelineVariant.TEXTURED.colorTargetState())
        //$$     .withPrimitiveTopology(PrimitiveTopology.QUADS)
        //$$     .withLocation(id("pipeline/glass"))
        //$$     .withVertexShader(Identifier.parse("weaveui:core/rounded_image"))
        //$$     .withFragmentShader(id("core/glass"))
        //$$     .withShaderDefine("LOCATED")
        //$$     .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        //$$     .withVertexBinding(0, GuiPipelines.ROUNDED_FORMAT)
        //$$     .build()
        //$$ return GuiPipeline.of { pipeline }
        //#else
        val builder = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(id("pipeline/glass"))
            .withVertexShader(Identifier.parse("weaveui:core/rounded_image"))
            .withFragmentShader(id("core/glass"))
            .withVertexBinding(0, GuiPipelines.ROUNDED_FORMAT)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
        //#if MC > 26.2
        //$$ builder.withShaderDefine("LOCATED")
        //#endif
        return RenderPipelines.register(builder.build())
        //#endif
    }

    /** Creates the pipeline before Minecraft loads the shaders. */
    fun install() = Unit
}
