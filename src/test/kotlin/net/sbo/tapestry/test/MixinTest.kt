package net.sbo.tapestry.test

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.spongepowered.asm.mixin.MixinEnvironment
import org.spongepowered.asm.mixin.transformer.IMixinTransformer

/** Applies every mixin without a full Minecraft client, the same check as in SBO. */
class MixinTest {
    @Test
    fun `mixins load successfully`() {
        val environment = MixinEnvironment.getCurrentEnvironment()
        Assertions.assertInstanceOf(IMixinTransformer::class.java, environment.activeTransformer)
        environment.audit()
    }

    @Test
    fun `every mixin of the config exists`() {
        val loader = javaClass.classLoader
        val config = checkNotNull(loader.getResourceAsStream("tapestry.mixins.json")).use { JsonParser.parseString(it.readAllBytes().decodeToString()).asJsonObject }
        val mixins = config.getAsJsonArray("client").map { it.asString }
        Assertions.assertTrue(mixins.isNotEmpty())
        for (mixin in mixins) checkNotNull(loader.getResource("net/sbo/tapestry/mixin/${mixin.replace('.', '/')}.class")) { "Mixin $mixin is missing" }
    }
}
