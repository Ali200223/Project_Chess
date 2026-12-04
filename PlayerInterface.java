import java.util.List;

public interface PlayerInterface {
    Move selectMove(ChessBoard board, List<Move> legalMoves) throws Exception;
   
    boolean isWhite();
   
}
