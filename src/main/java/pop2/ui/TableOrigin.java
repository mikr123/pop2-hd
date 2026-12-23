package pop2.ui;

/**
 * Where the land of the bigger table starts: the cell at its back corner and that cell's anchor on the canvas.
 *
 * @param cellX column of the back corner cell
 * @param cellY row of the back corner cell
 * @param anchorX canvas x of the anchor of that cell
 * @param anchorY canvas y of the anchor of that cell
 */
record TableOrigin(int cellX, int cellY, int anchorX, int anchorY) {
}
