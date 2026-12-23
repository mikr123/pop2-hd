package pop2.logic;

/**
 * A burning or fallen house, or whom the death creature killed: it stays on the map for a while and then disappears.
 *
 * @param ticksLeft the ticks until it disappears
 */
record Ruin(int ticksLeft) implements Role {

  Ruin {
    ticksLeft = Bits.unsignedWord(ticksLeft);
  }

  @Override
  public int getCounter() {
    return ticksLeft;
  }
}
