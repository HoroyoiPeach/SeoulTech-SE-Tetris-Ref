package seoultech.se.tetris.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.blocks.ColumnBlock;
import seoultech.se.tetris.blocks.IBlock;
import seoultech.se.tetris.blocks.OBlock;
import seoultech.se.tetris.blocks.SBlock;
import seoultech.se.tetris.blocks.TBlock;

class GameEngineHoldTest {
    @Test
    void firstHoldConsumesNextAndSecondHoldWaitsUntilThePieceLocks() {
        GameEngineFixture fixture = new GameEngineFixture(
            new IBlock(), new OBlock(), new TBlock(), new SBlock());
        GameSnapshot started = fixture.engine.start().snapshot();
        assertNull(started.held());
        assertTrue(started.holdAvailable());

        fixture.engine.handle(GameCommand.ROTATE);
        int scoreBefore = fixture.score();
        GameSnapshot held = fixture.engine.handle(GameCommand.HOLD).snapshot();
        assertEquals("O", held.current().kind());
        assertEquals("T", held.next().kind());
        assertEquals("I", held.held().kind());
        assertEquals(1, held.held().cells().size(), "held piece returns to its spawn orientation");
        assertFalse(held.holdAvailable());
        assertEquals(scoreBefore, held.score());

        assertEquals(held, fixture.engine.handle(GameCommand.HOLD).snapshot(),
            "holding twice before a lock must be ignored");

        GameUpdate locked = fixture.engine.handle(GameCommand.HARD_DROP);
        GameSnapshot spawned = fixture.engine.continueAfterLock(
            locked.lockResolution().orElseThrow().turnId()).snapshot();
        assertTrue(spawned.holdAvailable());
        assertEquals("T", spawned.current().kind());
        assertEquals("S", spawned.next().kind());

        GameSnapshot swapped = fixture.engine.handle(GameCommand.HOLD).snapshot();
        assertEquals("I", swapped.current().kind());
        assertEquals("T", swapped.held().kind());
        assertEquals("S", swapped.next().kind(), "a swap must not consume the preview queue");
        assertFalse(swapped.holdAvailable());
    }

    @Test
    void randomizedItemKeepsItsExactShapeAndMarkerWhenHeld() {
        GameEngineFixture fixture = new GameEngineFixture(
            new GameConfig(GameMode.ITEM, Difficulty.NORMAL),
            new ColumnBlock(), new OBlock(), new IBlock());
        GameSnapshot.Piece original = fixture.engine.start().snapshot().current();

        fixture.engine.handle(GameCommand.ROTATE);
        GameSnapshot held = fixture.engine.handle(GameCommand.HOLD).snapshot();

        assertEquals(original, held.held(),
            "hold must preserve the generated item shape and marker while resetting rotation");
    }

    @Test
    void heldReplacementThatCannotSpawnEndsTheGame() {
        GameEngineFixture fixture = new GameEngineFixture(new IBlock(), new OBlock(), new TBlock());
        fixture.seed(new IBlock(), new OBlock(), 3, 10);
        fixture.fixed(3, 0);

        GameUpdate result = fixture.engine.handle(GameCommand.HOLD);

        assertEquals(GamePhase.GAME_OVER, result.snapshot().phase());
        assertTrue(result.gameEnd().isPresent());
    }

    @Test
    void battlePlayersOwnIndependentHoldSlots() {
        BattleMatch match = new BattleMatch(
            new GameEngine(new GameConfig(GameMode.CLASSIC, Difficulty.NORMAL),
                new GameEngineFixture.QueueBlockSource(
                    new IBlock(), new OBlock(), new TBlock(), new SBlock())),
            new GameEngine(new GameConfig(GameMode.CLASSIC, Difficulty.NORMAL),
                new GameEngineFixture.QueueBlockSource(
                    new TBlock(), new SBlock(), new OBlock(), new IBlock())),
            GameMode.CLASSIC, new MatchClock(java.time.Duration.ofMinutes(3), System::nanoTime));
        match.start();

        BattleMatchSnapshot afterFirst = match.handle(PlayerSide.FIRST, GameCommand.HOLD).snapshot();
        assertEquals("I", afterFirst.first().held().kind());
        assertNull(afterFirst.second().held());

        BattleMatchSnapshot afterSecond = match.handle(PlayerSide.SECOND, GameCommand.HOLD).snapshot();
        assertEquals("I", afterSecond.first().held().kind());
        assertEquals("T", afterSecond.second().held().kind());
    }
}
