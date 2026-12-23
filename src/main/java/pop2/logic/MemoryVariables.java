package pop2.logic;

/**
 * A group of single values of the game that belong together. In the original's memory they lie scattered between
 * others, so each group knows the address of every value and picks it from the image of the whole memory.
 */
interface MemoryVariables {

  void read(MemoryImage image);

  void write(MemoryImage image);
}
