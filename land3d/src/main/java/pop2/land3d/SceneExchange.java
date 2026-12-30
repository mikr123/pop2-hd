package pop2.land3d;

import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Hands scenes from the thread of the window to that of the engine, and the finished pictures back.
 */
final class SceneExchange {

  /**
   * How long the window waits for a picture at most (the first one after the size changed).
   */
  private static final long LONGEST_WAIT_MILLIS = 2000;

  private final Deque<ByteBuffer> free = new ArrayDeque<>();

  /**
   * The next scene to draw, or null.
   */
  private SceneJob waiting;

  /**
   * Whether the engine draws a scene now.
   */
  private boolean drawing;

  private Finished finished;
  private int finishedCount;
  private boolean finishedTaken;
  private boolean failed;
  private boolean stopped;

  /**
   * A picture with the part of the screen it was drawn for.
   */
  record Finished(Frame frame, ByteBuffer pixels) {
  }

  synchronized void offer(SceneJob job) {
    waiting = job;
    notifyAll();
  }

  /**
   * Takes over the scene and returns the latest picture; waits for the scene's own when that picture has another place,
   * or anew is set. Null when there is none.
   */
  synchronized Finished swap(SceneJob job, boolean anew) {
    boolean fits = finished != null && finished.frame().equals(job.frame()) && !anew;
    if (!fits) { // (a scene drawn just now may still be an earlier one)
      waitWhileDrawing();
    }
    final Finished before = finished;
    waiting = job;
    notifyAll();
    final long end = System.currentTimeMillis() + LONGEST_WAIT_MILLIS;
    while (!fits && !failed && !stopped && System.currentTimeMillis() < end) {
      sleep(end - System.currentTimeMillis());
      fits = finished != null && finished != before && finished.frame().equals(job.frame());
    }
    // (the graphics card may still be translating its programs: rather the land as it was than none)
    if (failed || finished == null || !finished.frame().equals(job.frame())) {
      return null;
    }
    finishedTaken = true;
    return finished;
  }

  private void waitWhileDrawing() {
    waiting = null;
    final long end = System.currentTimeMillis() + LONGEST_WAIT_MILLIS;
    while (drawing && !failed && !stopped && System.currentTimeMillis() < end) {
      sleep(end - System.currentTimeMillis());
    }
  }

  private void sleep(long millis) {
    try {
      wait(Math.max(1, millis));
    } catch (InterruptedException interruption) {
      Thread.currentThread().interrupt();
      stopped = true;
    }
  }

  /**
   * The next scene to draw; waits for one. Null when the program ends.
   */
  synchronized SceneJob take() {
    while (waiting == null && !stopped) {
      sleep(LONGEST_WAIT_MILLIS);
    }
    if (stopped) {
      return null;
    }
    final SceneJob job = waiting;
    waiting = null;
    drawing = true;
    return job;
  }

  /**
   * A buffer of this many bytes that nobody reads any more.
   */
  synchronized ByteBuffer getFreeBuffer(int bytes) {
    while (!free.isEmpty()) {
      final ByteBuffer buffer = free.removeFirst();
      if (buffer.capacity() == bytes) {
        buffer.clear();
        return buffer;
      }
    }
    return BufferUtils.createByteBuffer(bytes);
  }

  synchronized void finish(Finished picture) {
    if (finished != null && !finishedTaken) {
      free.addLast(finished.pixels());
    }
    finished = picture;
    finishedCount++;
    finishedTaken = false;
    drawing = false;
    notifyAll();
  }

  synchronized void giveBack(ByteBuffer pixels) {
    free.addLast(pixels);
  }

  synchronized int getFinishedCount() {
    return finishedCount;
  }

  synchronized boolean isFailed() {
    return failed;
  }

  synchronized void fail(Throwable cause) {
    if (!failed) {
      System.err.println("land in 3D stopped: " + cause);
      cause.printStackTrace();
    }
    failed = true;
    drawing = false;
    notifyAll();
  }

  synchronized void stop() {
    stopped = true;
    notifyAll();
  }
}
