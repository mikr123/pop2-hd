package pop2.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntFunction;

/**
 * One of the lists that hold all objects of the game: the figures, the effects, the papal magnets, the wall pieces, the
 * trees and rocks. The number of places is fixed as in the original; a place is free while its object has owner 0.
 */
public final class ObjectList<T extends GameObject> implements MemoryPart, Iterable<T> {

  private final int start;
  private final int objectSize;
  private final List<T> objects;

  /**
   * start: the address of the first object in the original's memory, objectSize: the bytes of each; create: a new
   * object with this address.
   */
  ObjectList(int start, int objectSize, int count, IntFunction<T> create) {
    this.start = start;
    this.objectSize = objectSize;
    final List<T> created = new ArrayList<>(count);
    for (int number = 0; number < count; number++) {
      created.add(create.apply(start + objectSize * number));
    }
    objects = Collections.unmodifiableList(created);
  }

  public int getCount() {
    return objects.size();
  }

  /**
   * The object at this place, from 0.
   */
  public T get(int number) {
    return objects.get(number);
  }

  /**
   * The place of an object of this list.
   */
  public int getNumber(GameObject object) {
    return (object.getAddress() - start) / objectSize;
  }

  /**
   * The object with this address, or null when none of the list begins there.
   */
  T find(int address) {
    return isCovering(address) && (address - start) % objectSize == 0 ? get((address - start) / objectSize) : null;
  }

  /**
   * The first free place, or null when all are taken.
   */
  T findFree() {
    return findFreeFrom(0);
  }

  /**
   * The first free place from this one on, or null.
   */
  T findFreeFrom(int firstNumber) {
    for (int number = firstNumber; number < getCount(); number++) {
      if (get(number).getOwner() == 0) {
        return get(number);
      }
    }
    return null;
  }

  @Override
  public Iterator<T> iterator() {
    return objects.iterator();
  }

  // -- the original's memory -----------------------------------------------------------------------------------------

  @Override
  public int getStart() {
    return start;
  }

  @Override
  public int getSize() {
    return objectSize * getCount();
  }

  @Override
  public void read(MemoryImage image) {
    for (final T object : objects) {
      object.read(image);
    }
  }

  @Override
  public void write(MemoryImage image) {
    for (final T object : objects) {
      object.write(image);
    }
  }

  // (one object instead of the whole list, which would be slow)

  @Override
  public int getByte(int address) {
    return Bits.unsignedByte(toBytes(getObjectWith(address))[(address - start) % objectSize]);
  }

  @Override
  public void setByte(int address, int value) {
    final T object = getObjectWith(address);
    final byte[] bytes = toBytes(object);
    bytes[(address - start) % objectSize] = (byte) value;
    object.read(new MemoryImage(bytes, 0));
  }

  private T getObjectWith(int address) {
    return get((address - start) / objectSize);
  }

  private byte[] toBytes(T object) {
    final byte[] bytes = new byte[objectSize];
    object.write(new MemoryImage(bytes, 0));
    return bytes;
  }
}
