package net.sbo.tapestry.editor.tour

/**
 * The pages of the tour, in order.
 * @property mark The CSS class the panel gets, so the part the page talks about lights up. Null for none.
 */
internal enum class TourStep(val title: String, val text: String, val mark: String? = null) {
    WELCOME("Welcome to Tapestry", "Here you move and restyle everything on your screen. You see every change at once and Undo takes it back. This tour takes a minute."),
    FEATURES("Turn things on", "The Features tab lists all Tapestry can do. A switch turns a feature on, a click on its name opens its settings.", "tour-tabs"),
    MOVE("Move and resize", "Drag an element on your screen to move it. Scroll over it to change its size. The arrow keys move it pixel by pixel."),
    STYLE("Change the look", "Click an element for its menu: colors, fonts, corners, images and on which islands it shows. Simple at the top leaves only the most important settings."),
    SEARCH("Find a setting", "Type what you want to change, like font or coin gains, and click a result. Hold the mouse on any setting and it tells you what it does.", "tour-search"),
    HELPERS("Place things evenly", "Grid shows guide lines. Snap sticks elements to each other. Link then moves them together as a group. Hold Alt to move one freely.", "tour-switches"),
    LAYOUTS("Looks and profiles", "The gear has your profiles. A new one can start from a ready look like Minimal or Glass, and codes share your HUD with friends.", "tour-settings"),
    DONE("That is it", "Press H at any time for all keys and tips. The guide explains every feature with more detail.")
}
