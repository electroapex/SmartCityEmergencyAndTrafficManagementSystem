package com.smartcity.cli.interactive;

/**
 * Index arithmetic for a vertical selection list. Keeping this state machine
 * separate from terminal I/O makes navigation behavior unit-testable.
 */
public final class SelectionModel {

    private final int size;
    private int selectedIndex;

    public SelectionModel(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive");
        }
        this.size = size;
    }

    public int size() {
        return size;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public void moveUp() {
        selectedIndex = Math.floorMod(selectedIndex - 1, size);
    }

    public void moveDown() {
        selectedIndex = Math.floorMod(selectedIndex + 1, size);
    }
}
