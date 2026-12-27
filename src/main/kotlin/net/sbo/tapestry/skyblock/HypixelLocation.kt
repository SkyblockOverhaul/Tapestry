package net.sbo.tapestry.skyblock

import it.unimi.dsi.fastutil.objects.Object2IntMap
import it.unimi.dsi.fastutil.objects.Object2IntMaps
import java.lang.reflect.Proxy
import java.util.Optional
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.sbo.tapestry.io.logger

/**
 * The server type and island from the Hypixel Mod API location event.
 * Only one mod may own the Hypixel channels. With hm-api or the official Hypixel Mod API loaded, Tapestry subscribes through that library
 * by reflection. Without either it registers the channels itself.
 */
internal object HypixelLocation {
    private const val SKYBLOCK = "SKYBLOCK"

    /** True on SkyBlock and false anywhere else on Hypixel. Null until a location came, so always null on other servers. */
    @Volatile
    var skyBlock: Boolean? = null
        private set

    @Volatile
    var island: String? = null
        private set

    /** Call it once during client initialization, before the network channels are fixed. A failure only logs and leaves [skyBlock] null. */
    fun install() {
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            skyBlock = null
            island = null
        }
        val loader = FabricLoader.getInstance()
        try {
            when {
                loader.isModLoaded("hm-api") -> hmApi()
                loader.isModLoaded("hypixel-mod-api") -> official()
                else -> own()
            }
        } catch (error: ReflectiveOperationException) {
            logger.warn("Hypixel location unavailable. Tapestry reads the scoreboard title instead.", error)
        } catch (error: IllegalArgumentException) {
            logger.warn("Hypixel channels are taken by another mod. Tapestry reads the scoreboard title instead.", error)
        }
    }

    /** The libraries report an optional of text or of an enum like value with a `name` method. */
    private fun accept(serverType: Any?) {
        val type = (serverType as? Optional<*>)?.orElse(null)
        val name = when (type) {
            null -> null
            is String -> type
            else -> runCatching { type.javaClass.getMethod("name").invoke(type) as String }.getOrElse { type.toString() }
        }
        skyBlock = name.equals(SKYBLOCK, ignoreCase = true)
    }

    private fun listener(type: Class<*>, method: String, packetType: String): Any =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, called, args ->
            when (called.name) {
                method -> {
                    val packet = args?.firstOrNull()
                    if (packet != null && packet.javaClass.name == packetType) {
                        accept(packet.javaClass.getMethod(serverTypeGetter(packet)).invoke(packet))
                        val getter = packet.javaClass.methods.firstOrNull { it.parameterCount == 0 && (it.name == "mode" || it.name == "getMode") }
                        val value = getter?.invoke(packet)
                        island = if (skyBlock == true) ((value as? Optional<*>)?.orElse(null) ?: value) as? String else null
                    }
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "Tapestry location listener"
                else -> null
            }
        }

    /** The two libraries name the getter of the server type differently. */
    private fun serverTypeGetter(packet: Any) = if (packet.javaClass.methods.any { it.name == "serverType" }) "serverType" else "getServerType"

    @Suppress("UNCHECKED_CAST")
    private fun hmApi() {
        val packet = Class.forName("net.azureaaron.hmapi.network.packet.v1.s2c.LocationUpdateS2CPacket")
        val id = packet.getField("ID").get(null)
        Class.forName("net.azureaaron.hmapi.network.HypixelNetworking")
            .getMethod("registerToEvents", Object2IntMap::class.java)
            .invoke(null, Object2IntMaps.singleton(id, 1))
        val callback = Class.forName("net.azureaaron.hmapi.events.HypixelPacketEvents\$PacketCallback")
        val event = Class.forName("net.azureaaron.hmapi.events.HypixelPacketEvents").getField("LOCATION_UPDATE").get(null) as Event<Any>
        event.register(listener(callback, "onPacket", packet.name))
    }

    private fun official() {
        val api = Class.forName("net.hypixel.modapi.HypixelModAPI").getMethod("getInstance").invoke(null)
        val packet = Class.forName("net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket")
        val handler = Class.forName("net.hypixel.modapi.handler.ClientboundPacketHandler")
        api.javaClass.getMethod("subscribeToEventPacket", Class::class.java).invoke(api, packet)
        api.javaClass.getMethod("createHandler", Class::class.java, handler).invoke(api, packet, listener(handler, "handle", packet.name))
    }

    private fun own() {
        PayloadTypeRegistry.clientboundPlay().register(Hello.TYPE, Hello.CODEC)
        PayloadTypeRegistry.clientboundPlay().register(Location.TYPE, Location.CODEC)
        PayloadTypeRegistry.serverboundPlay().register(Register.TYPE, Register.CODEC)
        ClientPlayNetworking.registerGlobalReceiver(Hello.TYPE) { _, _ -> ClientPlayNetworking.send(Register) }
        ClientPlayNetworking.registerGlobalReceiver(Location.TYPE) { payload, _ ->
            skyBlock = payload.skyBlock
            island = payload.island
        }
    }

    /** Only tells that this is Hypixel. Its content is skipped. */
    private object Hello : CustomPacketPayload {
        val TYPE = CustomPacketPayload.Type<Hello>(Identifier.fromNamespaceAndPath("hypixel", "hello"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, Hello> = StreamCodec.of({ _, _ -> }, { buf ->
            buf.skipBytes(buf.readableBytes())
            Hello
        })

        override fun type() = TYPE
    }

    /**
     * Wire format: a success flag, the version, the server name, then server type and mode, both optional.
     * A failed packet or an unknown version leaves the state unknown.
     */
    private class Location(val skyBlock: Boolean?, val island: String?) : CustomPacketPayload {
        override fun type() = TYPE

        companion object {
            val TYPE = CustomPacketPayload.Type<Location>(Identifier.fromNamespaceAndPath("hyevent", "location"))
            val CODEC: StreamCodec<RegistryFriendlyByteBuf, Location> = StreamCodec.of({ _, _ -> }, { buf ->
                var result: Boolean? = null
                var mode: String? = null
                try {
                    if (buf.isReadable && buf.readBoolean() && buf.isReadable && buf.readVarInt() == 1) {
                        buf.readUtf()
                        result = buf.isReadable && buf.readBoolean() && buf.readUtf().equals(SKYBLOCK, ignoreCase = true)
                        if (result && buf.isReadable) {
                            if (buf.readBoolean()) buf.readUtf()
                            if (buf.isReadable && buf.readBoolean()) mode = buf.readUtf()
                        }
                    }
                } catch (_: Exception) {
                    result = null
                    mode = null
                }
                buf.skipBytes(buf.readableBytes())
                Location(result, mode)
            })
        }
    }

    /** Subscribes to version 1 of the location event. */
    private object Register : CustomPacketPayload {
        val TYPE = CustomPacketPayload.Type<Register>(Identifier.fromNamespaceAndPath("hypixel", "register"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, Register> = StreamCodec.of({ buf, _ ->
            buf.writeVarInt(1)
            buf.writeVarInt(1)
            buf.writeUtf("hyevent:location")
            buf.writeVarInt(1)
        }, { buf ->
            buf.skipBytes(buf.readableBytes())
            Register
        })

        override fun type() = TYPE
    }
}
