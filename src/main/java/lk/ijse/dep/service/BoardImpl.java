package lk.ijse.dep.service;

public class BoardImpl implements Board {

    private final Piece[][] pieces; //game board
    private final BoardUI boardUI;

    public BoardImpl(BoardUI boardUI) { //initialize 2D array with EMPTY pieces
        this.boardUI = boardUI;
        pieces = new Piece[NUM_OF_COLS][NUM_OF_ROWS];  //cols and rows are defined in the board interface

        for (int i = 0; i < pieces.length; i++) {
            for (int j = 0; j < pieces[i].length; j++) {
                pieces[i][j] = Piece.EMPTY;
            }
        }
    }

    @Override
    public BoardUI getBoardUI() {
        return boardUI;
    }
    @Override
    public Piece[][] getPieces(){
        return pieces;
    }

    //-1  return if full
    @Override
    public int findNextAvailableSpot(int col) {
        if (col < 0 || col >= NUM_OF_COLS) {
            return -1;
        }

        for (int row = 0; row < NUM_OF_ROWS; row++) {
            if (pieces[col][row] == Piece.EMPTY) {
                return row; //first empty slot
            }
        }
        return -1; // column is full
    }

    @Override
    public boolean isLegalMove(int col) {
        if (findNextAvailableSpot(col) != -1) {
            return true;
        }
        return false;
    }

    @Override
    public boolean existLegalMoves() {
        for (int col = 0; col < NUM_OF_COLS; col++) {
            if (isLegalMove(col)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void updateMove(int col, Piece move) {
        int row = findNextAvailableSpot(col);
        if (row != -1) {
            pieces[col][row] = move;

        }
    }

    @Override
    public Winner findWinner() {
        //check horizontal wins
        for (int row = 0; row < NUM_OF_ROWS; row++) {
            for (int col = 0; col <= NUM_OF_COLS - 4; col++) {
                Piece piece = pieces[col][row];
                if (piece != Piece.EMPTY &&
                        piece == pieces[col + 1][row] &&
                        piece == pieces[col + 2][row] &&
                        piece == pieces[col + 3][row]) {
                    return new Winner(piece, col, row, col + 3, row);
                }
            }
        }

        // Check vertical wins
        for (int col = 0; col < NUM_OF_COLS; col++) {
            for (int row = 0; row <= NUM_OF_ROWS - 4; row++) {
                Piece piece = pieces[col][row];
                if (piece != Piece.EMPTY &&
                        piece == pieces[col][row + 1] &&
                        piece == pieces[col][row + 2] &&
                        piece == pieces[col][row + 3]) {
                    return new Winner(piece, col, row, col, row + 3);
                }
            }
        }

//        // Check diagonal (top-left to bottom-right)
//        for (int col = 0; col <= NUM_OF_COLS - 4; col++) {
//            for (int row = 0; row <= NUM_OF_ROWS - 4; row++) {
//                Piece piece = pieces[col][row];
//                if (piece != Piece.EMPTY &&
//                        piece == pieces[col + 1][row + 1] &&
//                        piece == pieces[col + 2][row + 2] &&
//                        piece == pieces[col + 3][row + 3]) {
//                    return new Winner(piece, col, row, col + 3, row + 3);
//                }
//            }
//        }
//
//        // Check diagonal (top-right to bottom-left)
//        for (int col = 3; col < NUM_OF_COLS; col++) {
//            for (int row = 0; row <= NUM_OF_ROWS - 4; row++) {
//                Piece piece = pieces[col][row];
//                if (piece != Piece.EMPTY &&
//                        piece == pieces[col - 1][row + 1] &&
//                        piece == pieces[col - 2][row + 2] &&
//                        piece == pieces[col - 3][row + 3]) {
//                    return new Winner(piece, col, row, col - 3, row + 3);
//                }
//            }
//        }

        // Check for tie (no empty spaces but no winner)
        if (!existLegalMoves()) {
            return new Winner(Piece.EMPTY);
        }

        // No winner yet
        return null;
    }
}
