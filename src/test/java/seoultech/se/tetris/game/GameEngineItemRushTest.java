package seoultech.se.tetris.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import seoultech.se.tetris.Difficulty;
import seoultech.se.tetris.GameMode;
import seoultech.se.tetris.blocks.AnchorBlock;
import seoultech.se.tetris.blocks.IBlock;
import seoultech.se.tetris.blocks.OBlock;

class GameEngineItemRushTest {
    private static final GameConfig RUSH =
        new GameConfig(GameMode.ITEM_RUSH, Difficulty.NORMAL);

    @Test
    void modesPublishTheirOwnItemIntervalsAndNames() {
        assertFalse(GameMode.CLASSIC.hasItems());
        assertEquals(0, GameMode.CLASSIC.itemInterval());
        assertTrue(GameMode.ITEM.hasItems());
        assertEquals(10, GameMode.ITEM.itemInterval());
        assertTrue(GameMode.ITEM_RUSH.hasItems());
        assertEquals(3, GameMode.ITEM_RUSH.itemInterval());
        assertEquals(GameMode.ITEM_RUSH, GameMode.parse(" item rush ").orElseThrow());
    }

    @Test
    void thirdClearedLineQueuesAnItemWhileTheOriginalItemModeStillWaitsForTen() {
        GameEngineFixture rush = oneLineClear(GameMode.ITEM_RUSH, new AnchorBlock());
        GameEngineFixture original = oneLineClear(GameMode.ITEM, new AnchorBlock());

        GameUpdate rushLock = rush.engine.handle(GameCommand.HARD_DROP);
        GameUpdate originalLock = original.engine.handle(GameCommand.HARD_DROP);

        assertEquals(3, rushLock.snapshot().clearedLines());
        assertEquals(1, rush.pendingItems());
        assertEquals(0, original.pendingItems());

        rush.engine.continueAfterLock(rushLock.lockResolution().orElseThrow().turnId());
        assertEquals("Anchor", rush.engine.snapshot().next().kind());
        assertEquals(1, rush.source.itemCalls);
    }

    @Test
    void fourLineClearFromTwoLinesEarnsBothThirdAndSixthLineItems() {
        GameEngineFixture fixture = new GameEngineFixture(RUSH);
        IBlock vertical = new IBlock();
        vertical.rotate();
        fixture.seed(vertical, new OBlock(), 3, 16);
        fixture.progress(0, 2, 1);
        for (int row = 16; row < 20; row++) {
            for (int column = 0; column < 10; column++) {
                if (column != 3) fixture.fixed(column, row);
            }
        }

        fixture.engine.handle(GameCommand.HARD_DROP);

        assertEquals(6, fixture.clearedLines());
        assertEquals(2, fixture.pendingItems());
    }

    @Test
    void itemRushUsesTheExistingItemEffectScoringAndBoardRules() {
        GameEngineFixture fixture = new GameEngineFixture(RUSH);
        fixture.seed(new AnchorBlock(), new OBlock(), 3, 8);
        fixture.fixed(3, 10, "A", 0xff123456, 0);
        fixture.fixed(2, 15, "X", 0xffabcdef, 0);

        fixture.engine.handle(GameCommand.LEFT);
        fixture.clear(3, 10);
        fixture.engine.handle(GameCommand.RIGHT);
        fixture.fixed(3, 15, "Y", 0xff111111, 0);

        GameUpdate locked = fixture.engine.handle(GameCommand.HARD_DROP);

        assertEquals(GamePhase.AWAITING_SPAWN, locked.snapshot().phase());
        assertEquals(5, locked.snapshot().score());
        assertEquals("X", locked.snapshot().fixedCells().get(15).get(2).text());
        assertNull(locked.snapshot().fixedCells().get(15).get(3));
        assertNull(locked.snapshot().fixedCells().get(18).get(3));
    }

    private static GameEngineFixture oneLineClear(GameMode mode, AnchorBlock award) {
        GameEngineFixture fixture = new GameEngineFixture(
            new GameConfig(mode, Difficulty.NORMAL), award);
        fixture.seed(new OBlock(), new OBlock(), 3, 18);
        fixture.progress(0, 2, 1);
        for (int column = 0; column < 10; column++) {
            if (column != 3 && column != 4) fixture.fixed(column, 19);
        }
        return fixture;
    }
}
