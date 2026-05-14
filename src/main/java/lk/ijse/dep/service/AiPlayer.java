package lk.ijse.dep.service;
import java.util.*;

public class AiPlayer extends Player {

    public AiPlayer(Board board) {
        super(board);
    }

    @Override
    public void movePiece(int col) {
        // No moves -> draw
        if (!board.existLegalMoves()) {
            board.getBoardUI().notifyWinner(new Winner(Piece.EMPTY));
            return;
        }

        Piece[][] gameState = board.getPieces();

        Node bestNode = MCTS.findNextMove(gameState, Piece.GREEN, 300, Math.sqrt(2));
        int aiCol = (bestNode != null) ? bestNode.moveColumn : -1;

        // Fallback in case MCTS fails or returns illegal column
        if (aiCol < 0 || !board.isLegalMove(aiCol)) {
            List<Integer> legal = GameHelpers.getLegalMoves(gameState);
            if (legal.isEmpty()) {
                board.getBoardUI().notifyWinner(new Winner(Piece.EMPTY));
                return;
            }
            aiCol = legal.get(new Random().nextInt(legal.size()));
        }

        board.updateMove(aiCol, Piece.GREEN);
        board.getBoardUI().update(aiCol, false);

        Winner winner = board.findWinner();
        if (winner != null) {
            board.getBoardUI().notifyWinner(winner);
        } else if (!board.existLegalMoves()) {
            board.getBoardUI().notifyWinner(new Winner(Piece.EMPTY));
        }
    }

    // --- Node representing a game state ---
    public static class Node {
        public Piece[][] state; // state[col][row]
        public Node parent;
        public List<Node> children = new ArrayList<>();
        public int visits = 0;
        public double wins = 0; // aggregated reward from AI perspective
        public Piece player; // player who made the move that produced this state (last mover)
        public int moveColumn = -1; // which column was played to reach this node (from parent)

        public Node(Piece[][] state, Node parent, Piece player, int moveColumn) {
            this.state = state;
            this.parent = parent;
            this.player = player;
            this.moveColumn = moveColumn;
        }

        public boolean isFullyExpanded() {
            List<Integer> legal = GameHelpers.getLegalMoves(state);
            return children.size() == legal.size();
        }

        public boolean isLeaf() {
            return children.isEmpty();
        }
    }

    // --- utilities ---
    private static Piece[][] copyBoard(Piece[][] src) {
        int cols = src.length;
        int rows = src[0].length;
        Piece[][] dst = new Piece[cols][rows];
        for (int c = 0; c < cols; c++) {
            System.arraycopy(src[c], 0, dst[c], 0, rows);
        }
        return dst;
    }

    private static Piece getOpponent(Piece p) {
        if (p == Piece.BLUE) return Piece.GREEN;
        if (p == Piece.GREEN) return Piece.BLUE;
        return Piece.EMPTY;
    }

    // --- Game helper functions for Connect Four ---
    public static class GameHelpers {
        // return list of legal columns (not full)
        public static List<Integer> getLegalMoves(Piece[][] board) {
            int cols = board.length;
            int rows = board[0].length;
            List<Integer> moves = new ArrayList<>();
            for (int c = 0; c < cols; c++) {
                if (board[c][rows - 1] == Piece.EMPTY) {
                    moves.add(c);
                }
            }
            return moves;
        }

        // apply move in-place, dropping piece to lowest empty row in column
        public static boolean makeMoveInPlace(Piece[][] board, int col, Piece player) {
            int rows = board[0].length;
            for (int r = 0; r < rows; r++) { // 0 is bottom
                if (board[col][r] == Piece.EMPTY) {
                    board[col][r] = player;
                    return true;
                }
            }
            return false; // column full
        }

        public static boolean isTerminal(Piece[][] board) {
            return getWinner(board) != null || getLegalMoves(board).isEmpty();
        }

        // returns winner Piece.BLUE or Piece.GREEN, Piece.EMPTY for draw, null for not finished
        public static Piece getWinner(Piece[][] board) {
            int cols = board.length;
            int rows = board[0].length;

            for (int c = 0; c < cols; c++) {
                for (int r = 0; r < rows; r++) {
                    Piece p = board[c][r];
                    if (p == Piece.EMPTY) continue;

                    // horizontal (to the right)
                    if (c + 3 < cols) {
                        if (board[c+1][r] == p && board[c+2][r] == p && board[c+3][r] == p) return p;
                    }
                    // vertical (upwards)
                    if (r + 3 < rows) {
                        if (board[c][r+1] == p && board[c][r+2] == p && board[c][r+3] == p) return p;
                    }
                    // // diagonal up-right
                    // if (c + 3 < cols && r + 3 < rows) {
                    //     if (board[c+1][r+1] == p && board[c+2][r+2] == p && board[c+3][r+3] == p) return p;
                    // }
                    // // diagonal up-left
                    // if (c - 3 >= 0 && r + 3 < rows) {
                    //     if (board[c-1][r+1] == p && board[c-2][r+2] == p && board[c-3][r+3] == p) return p;
                    // }
                }
            }

            if (getLegalMoves(board).isEmpty()) return Piece.EMPTY; // draw
            return null; // not terminal
        }
    }

    // --- MCTS main methods ---
    public static class MCTS {
        private static final Random RAND = new Random();

        public static Node findNextMove(Piece[][] rootState, Piece aiPiece, int iterations, double c) {
            Node root = new Node(copyBoard(rootState), null, getOpponent(aiPiece), -1);
            // root.player = last mover; AI to move now, so last mover is opponent.

            for (int i = 0; i < iterations; i++) {
                // 1. Selection
                Node promising = selectPromisingNode(root, c);

                // 2. Expansion
                if (!GameHelpers.isTerminal(promising.state)) {
                    expandNode(promising);
                }

                // 3. Simulation
                Node nodeToExplore = promising;
                if (!promising.children.isEmpty()) {
                    nodeToExplore = promising.children.get(RAND.nextInt(promising.children.size()));
                }

                double playoutResult = simulateRandomPlayout(nodeToExplore, aiPiece);

                // 4. Backpropagation
                backPropagate(nodeToExplore, playoutResult);
            }

            // 5. Choose the best move (most visits); null if no children
            return root.children.stream()
                    .max(Comparator.comparingInt(n -> n.visits))
                    .orElse(null);
        }

        private static Node selectPromisingNode(Node root, double c) {
            Node node = root;
            while (!GameHelpers.isTerminal(node.state) && node.isFullyExpanded()) {
                Node best = null;
                double bestValue = Double.NEGATIVE_INFINITY;
                for (Node child : node.children) {
                    double uct = uctValue(child, node.visits, c);
                    if (uct > bestValue) {
                        bestValue = uct;
                        best = child;
                    }
                }
                if (best == null) break;
                node = best;
            }
            return node;
        }

        private static void expandNode(Node node) {
            List<Integer> legalMoves = GameHelpers.getLegalMoves(node.state);
            Piece nextPlayer = getOpponent(node.player);

            for (int col : legalMoves) {
                boolean alreadyExists = node.children.stream().anyMatch(ch -> ch.moveColumn == col);
                if (alreadyExists) continue;

                Piece[][] newState = copyBoard(node.state);
                GameHelpers.makeMoveInPlace(newState, col, nextPlayer);
                node.children.add(new Node(newState, node, nextPlayer, col));
            }
        }

        private static double simulateRandomPlayout(Node node, Piece aiPiece) {
            Piece[][] tempState = copyBoard(node.state);
            Piece currentPlayer = getOpponent(node.player); // next to move

            if (GameHelpers.isTerminal(tempState)) {
                Piece winner = GameHelpers.getWinner(tempState);
                if (winner == aiPiece) return 1.0;
                if (winner == Piece.EMPTY) return 0.5;
                return 0.0;
            }

            while (!GameHelpers.isTerminal(tempState)) {
                List<Integer> moves = GameHelpers.getLegalMoves(tempState);
                int move = moves.get(RAND.nextInt(moves.size()));
                GameHelpers.makeMoveInPlace(tempState, move, currentPlayer);
                currentPlayer = getOpponent(currentPlayer);
            }

            Piece winner = GameHelpers.getWinner(tempState);
            if (winner == aiPiece) return 1.0;
            if (winner == Piece.EMPTY) return 0.5;
            return 0.0;
        }

        private static void backPropagate(Node node, double result) {
            Node temp = node;
            while (temp != null) {
                temp.visits++;
                temp.wins += result; // from AI perspective
                temp = temp.parent;
            }
        }

        private static double uctValue(Node node, int parentVisits, double c) {
            if (node.visits == 0) return Double.POSITIVE_INFINITY;
            double exploitation = node.wins / (double) node.visits;
            double exploration = c * Math.sqrt(Math.log(Math.max(1, parentVisits)) / (double) node.visits);
            return exploitation + exploration;
        }
    }
}