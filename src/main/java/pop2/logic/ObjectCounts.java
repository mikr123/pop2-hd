package pop2.logic;

/**
 * How many objects of each sort there are and how much mana the deities have, counted once for the status line.
 *
 * @param houses settlements
 * @param walkers walkers
 * @param others other objects with an owner
 * @param effects effect records in use
 * @param mana1 mana of deity 1
 * @param mana2 mana of deity 2
 */
public record ObjectCounts(int houses, int walkers, int others, int effects, long mana1, long mana2) {
}
