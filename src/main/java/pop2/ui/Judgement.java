package pop2.ui;

import java.util.List;

/**
 * What the progress picture after a won conquest level shows, for a window that draws it itself.
 *
 * @param land the colours of the 64 x 64 cells, row by row; 0 where there is sea
 * @param landVersion counts up with every change of the land
 * @param windUp how far the hand has drawn back for the next lightning (0 to 1)
 * @param lightnings how many have landed
 * @param deityFace the parts of the player's face, from the back to the front
 * @param judgeFace the same for the next opponent, who judges
 * @param awardNumber which of the statues for every 150 levels it is, from 0 on
 * @param award the original's picture of the statue (null: none yet)
 */
public record Judgement(
    int[] land,
    int landVersion,
    double windUp,
    int lightnings,
    List<MenuSheet.Image> deityFace,
    List<MenuSheet.Image> judgeFace,
    int awardNumber,
    MenuSheet.Image award) {

  /**
   * The lightnings are the experience points won, at most this many.
   */
  public static final int MOST_LIGHTNINGS = 5;

  /**
   * The size of a face; the places of its parts are relative to its corner.
   */
  public static final int FACE_WIDTH = 32;

  public static final int FACE_HEIGHT = 48;
}
