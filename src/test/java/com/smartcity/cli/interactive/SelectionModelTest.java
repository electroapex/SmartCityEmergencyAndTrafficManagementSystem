package com.smartcity.cli.interactive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SelectionModelTest {

    @Test
    void movesDownAndWraps() {
        SelectionModel model = new SelectionModel(3);

        assertEquals(0, model.selectedIndex());
        model.moveDown();
        assertEquals(1, model.selectedIndex());
        model.moveDown();
        model.moveDown();
        assertEquals(0, model.selectedIndex());
    }

    @Test
    void movesUpAndWraps() {
        SelectionModel model = new SelectionModel(3);

        model.moveUp();

        assertEquals(2, model.selectedIndex());
    }

    @Test
    void rejectsEmptySelections() {
        assertThrows(IllegalArgumentException.class, () -> new SelectionModel(0));
    }
}
