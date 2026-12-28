package net.sbo.tapestry.skyblock.pet.view

import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.sbo.tapestry.api.editor.HudEditorScreen
import net.sbo.tapestry.api.hud.Anchor
import net.sbo.tapestry.api.hud.HudLayout
import net.sbo.tapestry.skyblock.area.Area
import net.sbo.tapestry.skyblock.area.AreaRules
import net.sbo.tapestry.skyblock.gear.GearHud
import net.sbo.tapestry.skyblock.pet.PetFeed
import net.sbo.tapestry.skyblock.pet.data.Pet
import net.sbo.tapestry.skyblock.pet.data.PetTier
import net.sbo.tapestry.skyblock.pet.read.PetWidget
import net.sbo.tapestry.time.GameClock

/** The active pet with its level, XP and item. It is built again only when one of them changes. The editor shows a sample without a pet. */
internal class PetHud : GearHud("tapestry:pet", "Pet", HudLayout(Anchor.LEFT, 4f, 44f), PetLooks.parts) {
    private val view = PetView(element.look)
    private val glide = PetGlide()
    private var revision = -1
    private var widget = PetWidget.UNKNOWN
    private var editing = false

    override fun read(mc: Minecraft, player: LocalPlayer) {
        PetFeed.tick(mc)
        val editor = mc.gui.screen() is HudEditorScreen
        if (revision != PetFeed.tracker.revision || widget != PetFeed.widget || editing != editor || glide.moves(GameClock.now())) dirty = true
        revision = PetFeed.tracker.revision
        widget = PetFeed.widget
        editing = editor
    }

    override fun build() {
        val tracker = PetFeed.tracker
        val pet = tracker.current ?: if (editing) sample else return element.clear()
        val now = GameClock.now()
        val shown = pet.copy(xp = glide.xp(pet, now, view.glides))
        if (glide.moves(now)) dirty = true
        val shared = when {
            !view.shares -> emptyList()
            tracker.shared.isEmpty() && editing -> samples
            else -> (if (view.idle) tracker.box.shared.mapNotNull(tracker.box.pets::get) else tracker.shared).filter { it.uuid != pet.uuid }
        }
        view.build(element, shown, shared, if (tracker.current == null) null else hint(pet))
    }

    /** Dungeons never have the widget. Overflow XP from a menu is enough, then a widget without it is fine. */
    private fun hint(pet: Pet) = when {
        !view.hints || AreaRules.current == Area.DUNGEONS -> null
        widget == PetWidget.MISSING -> "Turn on the Pet widget with /widget"
        widget == PetWidget.BARE && pet.maxed && pet.progress < 1.0 && view.wantsOverflow -> "Open the Pets menu once for overflow XP"
        else -> null
    }

    private companion object {
        val sample by lazy { Pet("GRIFFIN", PetTier.LEGENDARY, 16_350_000.0, "FOUR_EYED_FISH") }
        val samples by lazy { listOf(Pet("BEE", PetTier.EPIC, 900_000.0), Pet("BLUE_WHALE", PetTier.LEGENDARY, 5_000_000.0)) }
    }
}
