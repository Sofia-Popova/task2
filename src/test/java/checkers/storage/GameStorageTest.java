package checkers.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import checkers.bot.Bots;
import checkers.bot.GameRunner;
import checkers.model.Game;
import checkers.storage.GameSnapshot.PieceDto;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameStorageTest {

    private static Game midGame() {
        Game g = new Game(3);
        Random rng = new Random(7);
        for (int i = 0; i < 60; i++) {
            g.apply(Bots.create("random").choose(g, rng));
        }
        return g;
    }

    private static void assertSameState(Game a, Game b) {
        assertEquals(a.playerCount(), b.playerCount());
        assertEquals(a.maxRounds(), b.maxRounds());
        assertEquals(a.currentPlayer(), b.currentPlayer());
        assertEquals(a.round(), b.round());
        assertEquals(a.outcome(), b.outcome());
        assertEquals(a.history(), b.history());
        for (int p = 0; p < a.playerCount(); p++) {
            assertEquals(a.piecesOf(p), b.piecesOf(p));
            assertEquals(a.moveCount(p), b.moveCount(p));
            assertEquals(a.finishedAt(p), b.finishedAt(p));
        }
    }

    @Test
    void freshGameSurvivesRoundTrip() {
        Game g = new Game(4, 50);
        assertSameState(g, GameStorage.fromJson(GameStorage.toJson(g)));
    }

    @Test
    void midGameSurvivesRoundTrip() {
        Game g = midGame();
        assertSameState(g, GameStorage.fromJson(GameStorage.toJson(g)));
    }

    @Test
    void loadedGameContinuesLikeTheOriginal() {
        Game original = midGame();
        Game copy = GameStorage.fromJson(GameStorage.toJson(original));
        Random a = new Random(99);
        Random b = new Random(99);
        for (int i = 0; i < 30; i++) {
            original.apply(Bots.create("greedy").choose(original, a));
            copy.apply(Bots.create("greedy").choose(copy, b));
        }
        assertSameState(original, copy);
    }

    @Test
    void finishedGameKeepsItsOutcome() {
        Game g = new Game(2);
        GameRunner.play(g, List.of(Bots.create("greedy"), Bots.create("balanced")), new Random(12345));
        assertTrue(g.isOver());
        Game copy = GameStorage.fromJson(GameStorage.toJson(g));
        assertTrue(copy.isOver());
        assertSameState(g, copy);
    }

    @Test
    void replayOfLoadedHistoryGivesSamePosition() {
        Game loaded = GameStorage.fromJson(GameStorage.toJson(midGame()));
        Game replay = Game.fromHistory(3, loaded.maxRounds(), loaded.history());
        for (int p = 0; p < 3; p++) {
            assertEquals(loaded.piecesOf(p), replay.piecesOf(p));
        }
        assertEquals(loaded.currentPlayer(), replay.currentPlayer());
    }

    @Test
    void sameStateGivesIdenticalJson() {
        Game g = midGame();
        String json = GameStorage.toJson(g);
        assertEquals(json, GameStorage.toJson(g));
        assertEquals(json, GameStorage.toJson(GameStorage.fromJson(json)));
    }

    @Test
    void saveAndLoadThroughFile(@TempDir Path dir) throws IOException {
        Game g = midGame();
        Path file = dir.resolve("saves").resolve("game.json");
        GameStorage.save(g, file);
        assertSameState(g, GameStorage.load(file));
    }

    @Test
    void loadingMissingFileThrowsIoException(@TempDir Path dir) {
        assertThrows(IOException.class, () -> GameStorage.load(dir.resolve("net-takogo.json")));
    }

    @Test
    void brokenJsonThrowsStorageException() {
        assertThrows(StorageException.class, () -> GameStorage.fromJson("{ битый json"));
    }

    @Test
    void emptyTextThrowsStorageException() {
        assertThrows(StorageException.class, () -> GameStorage.fromJson(""));
    }

    @Test
    void unknownFormatVersionThrows() {
        String json = GameStorage.toJson(new Game(2));
        assertTrue(json.contains("\"version\": 1"));
        String changed = json.replace("\"version\": 1", "\"version\": 99");
        assertThrows(StorageException.class, () -> GameStorage.fromJson(changed));
    }

    @Test
    void missingFieldsThrow() {
        assertThrows(StorageException.class, () -> GameStorage.fromJson("{\"version\": 1}"));
    }

    @Test
    void twoPiecesOnOneCellThrow() {
        GameSnapshot s = GameStorage.snapshot(new Game(2));
        List<PieceDto> pieces = new ArrayList<>(s.pieces());
        pieces.add(pieces.get(0));
        GameSnapshot bad = new GameSnapshot(s.version(), s.playerCount(), s.maxRounds(), s.currentPlayer(),
                s.round(), s.moveCounts(), s.finishedAt(), pieces, s.history(), s.outcome());
        assertThrows(StorageException.class, () -> GameStorage.restore(bad));
    }

    @Test
    void currentPlayerOutOfRangeThrows() {
        GameSnapshot s = GameStorage.snapshot(new Game(2));
        GameSnapshot bad = new GameSnapshot(s.version(), s.playerCount(), s.maxRounds(), 5,
                s.round(), s.moveCounts(), s.finishedAt(), s.pieces(), s.history(), s.outcome());
        assertThrows(StorageException.class, () -> GameStorage.restore(bad));
    }
}