package mines;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Set;

import javax.swing.JLabel;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class BoardTest {

    private Board board;
    private JLabel statusbar;

    @BeforeAll
    static void enableHeadlessMode() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void setUp() {
        statusbar = new JLabel();
        board = new Board(statusbar);
    }

    @Test
    void testGameWinByMarkingRemainingMines() throws Exception {
        Set<Integer> mines = Set.of(3);
        int[] field = buildCoveredField(2, 2, mines);
        uncoverCells(field, 0, 1, 2);
        markCells(field, 3);
        configureBoard(2, 2, mines.size(), field, 0);

        paintBoard();

        assertFalse(getBooleanField("inGame"), "Game should finish after all safe cells are revealed");
        assertEquals("Game won", statusbar.getText(), "Winning paint should update the status bar");
    }

    @Test
    void testGameWinAfterUncoveringLastCell() throws Exception {
        Set<Integer> mines = Set.of(3);
        int[] field = buildCoveredField(2, 2, mines);
        uncoverCells(field, 0, 1);
        markCells(field, 3);
        configureBoard(2, 2, mines.size(), field, 0);

        clickCell(1, 0, MouseEvent.BUTTON1);
        paintBoard();

        int[] currentField = getFieldArray();
        assertEquals(1, currentField[2], "The final safe cell should be uncovered with its neighbour count");
        assertFalse(getBooleanField("inGame"), "Uncovering the last safe cell should end the game");
        assertEquals("Game won", statusbar.getText(), "Status bar should report a victory");
    }

    @Test
    void testGameLoseByLeftClickingMine() throws Exception {
        Set<Integer> mines = Set.of(0);
        int[] field = buildCoveredField(2, 2, mines);
        configureBoard(2, 2, mines.size(), field, mines.size());

        clickCell(0, 0, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        assertEquals(getIntField("MINE_CELL"), currentField[0], "Clicking a mine should uncover it");
        assertFalse(getBooleanField("inGame"), "Game must end after triggering a mine");

        paintBoard();
        assertEquals("Game lost", statusbar.getText(), "Losing paint should update the status bar");
    }

    @Test
    void testGameLoseAfterMarkingButClickingMine() throws Exception {
        Set<Integer> mines = Set.of(0, 8);
        int[] field = buildCoveredField(3, 3, mines);
        markCells(field, 0);
        configureBoard(3, 3, mines.size(), field, 1);

        clickCell(2, 2, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        assertEquals(getIntField("MARKED_MINE_CELL"), currentField[0], "Previously marked mine should remain marked");
        assertEquals(getIntField("MINE_CELL"), currentField[8], "The clicked mine should be uncovered");
        assertFalse(getBooleanField("inGame"), "Clicking an unmarked mine should end the game");

        paintBoard();
        assertEquals("Game lost", statusbar.getText(), "Status bar should indicate a loss");
    }

    @Test
    void testNoMarksLeftStatusWhenOutOfFlags() throws Exception {
        Set<Integer> mines = Set.of(0);
        int[] field = buildCoveredField(2, 2, mines);
        configureBoard(2, 2, mines.size(), field, 0);

        int expected = getFieldArray()[1];
        clickCell(0, 1, MouseEvent.BUTTON3);

        assertEquals("No marks left", statusbar.getText(), "Status bar should warn when no marks are available");
        assertEquals(expected, getFieldArray()[1], "The cell should remain covered when no marks are left");
    }

    @Test
    void testCornerCellRevealExpandsNeighbors() throws Exception {
        Set<Integer> mines = Set.of();
        int[] field = buildCoveredField(3, 3, mines);
        configureBoard(3, 3, 0, field, 0);

        clickCell(0, 0, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        for (int value : currentField) {
            assertTrue(value <= getIntField("MINE_CELL"), "Empty corner should reveal surrounding cells");
        }

        paintBoard();
        assertEquals("Game won", statusbar.getText(), "Revealing the entire empty board should win the game");
    }

    @Test
    void testEdgeCellRevealCountsAdjacentMines() throws Exception {
        Set<Integer> mines = Set.of(0, 8);
        int[] field = buildCoveredField(3, 3, mines);
        configureBoard(3, 3, mines.size(), field, mines.size());

        clickCell(0, 1, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        int expected = calculateAdjacentMines(1, 3, 3, mines);
        assertEquals(expected, currentField[1], "Edge cell should show the correct number of adjacent mines");
    }

    @Test
    void testBoundaryMineCountDoesNotOverflow() throws Exception {
        Set<Integer> mines = Set.of();
        int rows = 4;
        int cols = 4;
        int[] field = buildCoveredField(rows, cols, mines);
        field[(rows - 1) * cols + (cols - 1)] = getIntField("EMPTY_CELL");
        configureBoard(rows, cols, 0, field, 0);

        board.find_empty_cells((rows - 1) * cols + (cols - 1));

        int[] currentField = getFieldArray();
        for (int i = 0; i < currentField.length; i++) {
            assertTrue(currentField[i] <= getIntField("MINE_CELL"), "Boundary expansion should stay within the board");
        }
    }

    @Test
    void testSmallBoardConfiguration() throws Exception {
        setIntField("rows", 8);
        setIntField("cols", 8);
        setIntField("mines", 10);

        board.newGame();

        assertEquals(64, getIntField("all_cells"), "8x8 board should have 64 cells");
        assertEquals(64, getFieldArray().length, "Field array should match the number of cells");
        assertEquals(10, getIntField("mines_left"), "Mine counter should match the configured mines");
        assertEquals("10", statusbar.getText(), "Status bar should show the number of mines");
    }

    @Test
    void testLargeBoardConfiguration() throws Exception {
        setIntField("rows", 20);
        setIntField("cols", 20);
        setIntField("mines", 80);

        board.newGame();

        assertEquals(400, getIntField("all_cells"), "20x20 board should have 400 cells");
        assertEquals(400, getFieldArray().length, "Field array should match the number of cells");
        assertEquals(80, getIntField("mines_left"), "Mine counter should match the configured mines");
        assertEquals("80", statusbar.getText(), "Status bar should reflect the mine count");
    }

    @Test
    void testAllMinesInCorner() throws Exception {
        int rows = 4;
        int cols = 4;
        Set<Integer> mines = Set.of(0, 1, 4, 5);
        int[] field = buildCoveredField(rows, cols, mines);
        configureBoard(rows, cols, mines.size(), field, mines.size());

        clickCell(2, 2, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        int expected = calculateAdjacentMines(10, rows, cols, mines);
        assertEquals(expected, currentField[10], "Cell near clustered corner mines should show correct count");
    }

    @Test
    void testMinesInPatternPropagation() throws Exception {
        int rows = 5;
        int cols = 5;
        Set<Integer> mines = Set.of(2, 7, 12, 17, 22);
        int[] field = buildCoveredField(rows, cols, mines);
        configureBoard(rows, cols, mines.size(), field, mines.size());

        clickCell(0, 0, MouseEvent.BUTTON1);

        int[] currentField = getFieldArray();
        for (int mine : mines) {
            assertEquals(getIntField("COVERED_MINE_CELL"), currentField[mine], "Patterned mines should remain covered after expansion");
        }
        for (int col = 0; col < 2; col++) {
            for (int row = 0; row < rows; row++) {
                int index = row * cols + col;
                assertTrue(currentField[index] <= getIntField("MINE_CELL"), "Cells left of the mine wall should be uncovered");
            }
        }
    }

    @Test
    void testBoardWithNoMinesWinsImmediately() throws Exception {
        int rows = 3;
        int cols = 3;
        int[] field = buildCoveredField(rows, cols, Set.of());
        configureBoard(rows, cols, 0, field, 0);

        clickCell(1, 1, MouseEvent.BUTTON1);
        paintBoard();

        assertFalse(getBooleanField("inGame"), "Board without mines should finish after revealing the first cell");
        assertEquals("Game won", statusbar.getText(), "Status bar should immediately show a win for an empty board");
    }

    @Test
    void testClickingMarkedCellDoesNotChangeState() throws Exception {
        int rows = 3;
        int cols = 3;
        int[] field = buildCoveredField(rows, cols, Set.of(4));
        field[0] = getIntField("MARKED_MINE_CELL");
        configureBoard(rows, cols, 1, field, 0);

        clickCell(0, 0, MouseEvent.BUTTON1);

        assertEquals(getIntField("MARKED_MINE_CELL"), getFieldArray()[0], "Marked cells should remain marked on left click");
        assertTrue(getBooleanField("inGame"), "Clicking a marked cell should not end the game");
    }

    @Test
    void testMousePressAfterGameOverStartsNewGame() throws Exception {
        setIntField("rows", 2);
        setIntField("cols", 2);
        setIntField("mines", 1);
        setField("field", new int[] {getIntField("MINE_CELL"), 0, 0, 0});
        setBooleanField("inGame", false);
        setIntField("mines_left", 0);
        statusbar.setText("0");

        int cellSize = getIntField("CELL_SIZE");
        pressMouse(10 * cellSize, 10 * cellSize, MouseEvent.BUTTON1);

        assertTrue(getBooleanField("inGame"), "Pressing a cell after game over should start a new game");
        assertEquals(getIntField("mines"), getIntField("mines_left"),
                "Mine counter should reset when a new game begins");
        assertEquals(Integer.toString(getIntField("mines_left")), statusbar.getText(),
                "Status bar should display refreshed mine count after restart");
    }

    private void configureBoard(int rows, int cols, int mines, int[] fieldValues, int minesLeft) throws Exception {
        setIntField("rows", rows);
        setIntField("cols", cols);
        setIntField("mines", mines);
        setIntField("all_cells", rows * cols);
        setField("field", Arrays.copyOf(fieldValues, fieldValues.length));
        setBooleanField("inGame", true);
        setIntField("mines_left", minesLeft);
        statusbar.setText(Integer.toString(minesLeft));
    }

    private int[] buildCoveredField(int rows, int cols, Set<Integer> mines) throws Exception {
        int cover = getIntField("COVER_FOR_CELL");
        int coveredMine = getIntField("COVERED_MINE_CELL");
        int[] field = new int[rows * cols];
        Arrays.fill(field, cover);
        for (int position : mines) {
            field[position] = coveredMine;
            int mineRow = position / cols;
            int mineCol = position % cols;
            for (int row = mineRow - 1; row <= mineRow + 1; row++) {
                for (int col = mineCol - 1; col <= mineCol + 1; col++) {
                    if (row < 0 || row >= rows || col < 0 || col >= cols) {
                        continue;
                    }
                    int index = row * cols + col;
                    if (index == position) {
                        continue;
                    }
                    if (field[index] != coveredMine) {
                        field[index] += 1;
                    }
                }
            }
        }
        return field;
    }

    private void uncoverCells(int[] field, int... indexes) throws Exception {
        int cover = getIntField("COVER_FOR_CELL");
        for (int index : indexes) {
            if (field[index] >= cover) {
                field[index] -= cover;
            }
        }
    }

    private void markCells(int[] field, int... indexes) throws Exception {
        int mark = getIntField("MARK_FOR_CELL");
        for (int index : indexes) {
            field[index] += mark;
        }
    }

    private void clickCell(int row, int col, int button) throws Exception {
        int cellSize = getIntField("CELL_SIZE");
        int x = (col * cellSize) + cellSize / 2;
        int y = (row * cellSize) + cellSize / 2;
        pressMouse(x, y, button);
    }

    private void pressMouse(int x, int y, int button) throws Exception {
        MouseEvent event = new MouseEvent(board, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, y, 1, false, button);
        MouseListener[] listeners = board.getMouseListeners();
        assertTrue(listeners.length > 0, "Board should register a mouse listener");
        listeners[0].mousePressed(event);
    }

    private void paintBoard() throws Exception {
        int cellSize = getIntField("CELL_SIZE");
        int width = getIntField("cols") * cellSize;
        int height = getIntField("rows") * cellSize;
        BufferedImage image = new BufferedImage(Math.max(1, width), Math.max(1, height), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            board.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }

    private int calculateAdjacentMines(int index, int rows, int cols, Set<Integer> mines) {
        int row = index / cols;
        int col = index % cols;
        int count = 0;
        for (int r = row - 1; r <= row + 1; r++) {
            for (int c = col - 1; c <= col + 1; c++) {
                if (r < 0 || r >= rows || c < 0 || c >= cols || (r == row && c == col)) {
                    continue;
                }
                int neighbor = r * cols + c;
                if (mines.contains(neighbor)) {
                    count++;
                }
            }
        }
        return count;
    }

    private int[] getFieldArray() throws Exception {
        return (int[]) getField("field");
    }

    private void setField(String name, Object value) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(board, value);
    }

    private void setIntField(String name, int value) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(board, value);
    }

    private void setBooleanField(String name, boolean value) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setBoolean(board, value);
    }

    private int getIntField(String name) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(board);
    }

    private boolean getBooleanField(String name) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.getBoolean(board);
    }

    private Object getField(String name) throws Exception {
        Field field = Board.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(board);
    }
}
