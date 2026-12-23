package pop2.logic;

/**
 * One thing a computer deity likes to do. Every level gives it a list of such entries, from which it chooses.
 *
 * @param command the command
 * @param aim how it is aimed
 */
public record StrategyEntry(int command, int aim) {
}
