package pop2.ui;

/**
 * One line of a tooltip.
 *
 * @param text the text
 * @param colour the colour as RRGGBB, or null for the usual colour of the line
 */
public record TooltipLine(String text, String colour) {
}
