package checkers.storage;

import java.util.List;

/**
 * Снимок состояния партии из простых данных: именно он записывается в JSON.
 * Отделён от {@code Game}, чтобы формат файла не зависел от устройства модели.
 *
 * @param version       версия формата файла
 * @param playerCount   число игроков
 * @param maxRounds     лимит кругов
 * @param currentPlayer чей ход
 * @param round         сыграно кругов
 * @param moveCounts    число ходов у каждого игрока
 * @param finishedAt    ход финиша у каждого игрока (0 — не финишировал)
 * @param pieces        все шашки на поле
 * @param history       журнал ходов
 * @param outcome       итог партии или {@code null}
 */
public record GameSnapshot(int version, int playerCount, int maxRounds, int currentPlayer, int round,
                           int[] moveCounts, int[] finishedAt,
                           List<PieceDto> pieces, List<MoveDto> history, OutcomeDto outcome) {

    /** Шашка координаты клетки и кто */
    public record PieceDto(int q, int r, int owner) { }

    /** откуда и куда */
    public record MoveDto(int fromQ, int fromR, int toQ, int toR) { }

    /** Итог причина и победители. */
    public record OutcomeDto(String reason, List<Integer> winners) { }
}
