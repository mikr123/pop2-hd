package pop2.logic;

/**
 * What a figure is at the moment: a walker, a settlement or a ruin. The figure itself stays the same object when its
 * role changes, so everybody who fights, hunts or follows it still finds it.
 *
 * <p>Each role counts something else, but the original has only one place for the number (+0x14) and does not clear it
 * when the role changes. So the next role goes on with the count of the one before.
 */
interface Role {

  /**
   * The count as the original keeps it: 16 bits without a sign.
   */
  int getCounter();
}
