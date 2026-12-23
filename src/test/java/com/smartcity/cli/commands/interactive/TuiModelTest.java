package com.smartcity.cli.commands.interactive;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuiModelTest {

    private static TuiModel model() {
        return new TuiModel(tree());
    }

    private static NavNode tree() {
        return new NavNode("smartcity", "root", List.of(
                new NavNode("emergency", "Emergency management", List.of(
                        new NavNode("add", "Add emergency", List.of()),
                        new NavNode("list", "List emergencies", List.of()))),
                new NavNode("hospital", "Hospital management", List.of(
                        new NavNode("list", "List hospitals", List.of())))));
    }

    @Test
    void startsAtRootWithTheFirstItemSelected() {
        TuiModel model = model();

        assertEquals(List.of("smartcity"), model.path());
        assertEquals("smartcity", model.breadcrumb());
        assertEquals(2, model.items().size());
        assertEquals("emergency", model.selectedItem().name());
        assertTrue(model.atRoot());
    }

    @Test
    void movesAndWrapsInBothDirections() {
        TuiModel model = model();

        model.moveDown();
        assertEquals("hospital", model.selectedItem().name());
        model.moveDown();
        assertEquals("emergency", model.selectedItem().name());
        model.moveUp();
        assertEquals("hospital", model.selectedItem().name());
    }

    @Test
    void entersGroupsAndBackRestoresThePreviousSelection() {
        TuiModel model = model();
        model.moveDown();

        assertTrue(model.enter());
        assertEquals(List.of("smartcity", "hospital"), model.path());
        assertEquals("list", model.selectedItem().name());
        assertEquals("smartcity > hospital", model.breadcrumb());

        assertTrue(model.back());
        assertEquals(List.of("smartcity"), model.path());
        assertEquals("hospital", model.selectedItem().name());
    }

    @Test
    void backAtRootDoesNothing() {
        TuiModel model = model();

        assertFalse(model.back());
        assertTrue(model.atRoot());
    }

    @Test
    void searchFiltersItemsAndResetsSelection() {
        TuiModel model = model();
        model.moveDown();

        model.beginSearch();
        for (char character : "emerg".toCharArray()) {
            model.appendSearch(character);
        }

        assertTrue(model.isSearching());
        assertEquals(1, model.items().size());
        assertEquals("emergency", model.selectedItem().name());

        model.cancelSearch();
        assertFalse(model.isSearching());
        assertEquals("", model.searchQuery());
        assertEquals(2, model.items().size());
    }

    @Test
    void committedSearchStaysUntilCleared() {
        TuiModel model = model();
        model.beginSearch();
        model.appendSearch('h');
        model.appendSearch('o');
        model.commitSearch();

        assertTrue(model.hasSearchQuery());
        assertEquals(1, model.items().size());

        model.clearSearch();
        assertFalse(model.hasSearchQuery());
        assertEquals(2, model.items().size());
    }

    @Test
    void enteringAGroupClearsTheSearch() {
        TuiModel model = model();
        model.beginSearch();
        model.appendSearch('h');
        model.appendSearch('o');
        model.commitSearch();
        assertEquals("hospital", model.selectedItem().name());

        model.enter();

        assertFalse(model.hasSearchQuery());
        assertEquals(List.of("smartcity", "hospital"), model.path());
    }

    @Test
    void selectingALeafShowsAStatusMessage() {
        TuiModel model = model();
        model.enter();
        assertEquals("add", model.selectedItem().name());

        assertFalse(model.enter());
        assertFalse(model.statusMessage().isBlank());
    }

    @Test
    void helpToggles() {
        TuiModel model = model();

        assertFalse(model.helpVisible());
        model.toggleHelp();
        assertTrue(model.helpVisible());
        model.toggleHelp();
        assertFalse(model.helpVisible());
    }

    @Test
    void detailOffsetResetsOnNavigationAndNeverGoesNegative() {
        TuiModel model = model();

        model.scrollDetails(5);
        assertEquals(5, model.detailOffset());
        model.moveDown();
        assertEquals(0, model.detailOffset());
        model.scrollDetails(-10);
        assertEquals(0, model.detailOffset());
    }

    @Test
    void breadcrumbReflectsTheStack() {
        TuiModel model = model();
        model.enter();
        assertEquals("smartcity > emergency", model.breadcrumb());
        assertNotEquals("smartcity", model.breadcrumb());
    }
}
