package checkers.storage;

import checkers.model.Game;
import checkers.model.Hex;
import checkers.model.Move;
import checkers.model.Outcome;
import checkers.storage.GameSnapshot.MoveDto;
import checkers.storage.GameSnapshot.OutcomeDto;
import checkers.storage.GameSnapshot.PieceDto;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Сохранение и загрузка партии в JSON
 */
public final class GameStorage {

    public static final int FORMAT_VERSION = 1;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private GameStorage() { }

    /**
     * Делает снимок текущего состояния партии
     */
    public static GameSnapshot snapshot(Game game) {
        int n = game.playerCount();
        List<PieceDto> pieces = IntStream.range(0, n).boxed()
                .flatMap(p -> game.piecesOf(p).stream().map(h -> new PieceDto(h.q(), h.r(), p)))
                .toList();
        List<MoveDto> history = game.history().stream()
                .map(m -> new MoveDto(m.from().q(), m.from().r(), m.to().q(), m.to().r()))
                .toList();
        int[] moveCounts = IntStream.range(0, n).map(game::moveCount).toArray();
        int[] finishedAt = IntStream.range(0, n).map(game::finishedAt).toArray();
        OutcomeDto outcome = game.outcome()
                .map(o -> new OutcomeDto(o.reason().name(), List.copyOf(o.winners())))
                .orElse(null);
        return new GameSnapshot(FORMAT_VERSION, n, game.maxRounds(), game.currentPlayer(), game.round(),
                moveCounts, finishedAt, pieces, history, outcome);
    }

    /**
     * Собирает партию из снимка
     *  s снимок
     *  восстановленная партия
     *  StorageException если снимок неполный или противоречивый
     */
    public static Game restore(GameSnapshot s) {
        if (s == null) {
            throw new StorageException("Пустое состояние партии");
        }
        if (s.version() != FORMAT_VERSION) {
            throw new StorageException("Неподдерживаемая версия формата: " + s.version());
        }
        if (s.moveCounts() == null || s.finishedAt() == null || s.pieces() == null || s.history() == null) {
            throw new StorageException("В файле не хватает обязательных полей");
        }
        try {
            Map<Hex, Integer> placement = new HashMap<>();
            for (PieceDto p : s.pieces()) {
                Hex cell = new Hex(p.q(), p.r());
                if (placement.put(cell, p.owner()) != null) {
                    throw new StorageException("Две шашки на одной клетке: " + cell);
                }
            }
            List<Move> history = s.history().stream()
                    .map(m -> new Move(new Hex(m.fromQ(), m.fromR()), new Hex(m.toQ(), m.toR())))
                    .toList();
            Outcome outcome = null;
            if (s.outcome() != null) {
                outcome = new Outcome(Outcome.Reason.valueOf(s.outcome().reason()),
                        List.copyOf(s.outcome().winners()));
            }
            return Game.restore(s.playerCount(), s.maxRounds(), placement, s.currentPlayer(), s.round(),
                    s.moveCounts(), s.finishedAt(), history, outcome);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new StorageException("Некорректное состояние партии: " + e.getMessage(), e);
        }
    }

    /**
     * Переводит партию в JSON-текст
     * @param game партия
     * @return JSON
     */
    public static String toJson(Game game) {
        return GSON.toJson(snapshot(game));
    }

    /**
     * Восстанавливает партию из JSON-текста
     */
    public static Game fromJson(String json) {
        try {
            return restore(GSON.fromJson(json, GameSnapshot.class));
        } catch (JsonParseException e) {
            throw new StorageException("Некорректный JSON: " + e.getMessage(), e);
        }
    }

    /**
     * Сохраняет партию в файл (папки по пути создаются при необходимости)
     */
    public static void save(Game game, Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, toJson(game), StandardCharsets.UTF_8);
    }

    /**
     * Загружает партию из файла
     */
    public static Game load(Path file) throws IOException {
        return fromJson(Files.readString(file, StandardCharsets.UTF_8));
    }
}
