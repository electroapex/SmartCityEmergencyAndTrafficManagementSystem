package com.smartcity.algorithms;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HospitalAVLTreeTest {

    @Test
    void llCaseUsesRightRotation() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        tree.insert("P-003", "c");
        tree.insert("P-002", "b");
        tree.insert("P-001", "a");

        assertEquals("P-002", tree.root().patientId());
        assertEquals("P-001", tree.root().leftId());
        assertEquals("P-003", tree.root().rightId());
        assertEquals(0, tree.root().balanceFactor());
        assertTrue(tree.isValidAvl());
    }

    @Test
    void rrCaseUsesLeftRotation() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        tree.insert("P-001", "a");
        tree.insert("P-002", "b");
        tree.insert("P-003", "c");

        assertEquals("P-002", tree.root().patientId());
        assertEquals("P-001", tree.root().leftId());
        assertEquals("P-003", tree.root().rightId());
        assertTrue(tree.isValidAvl());
    }

    @Test
    void lrCaseUsesLeftThenRightRotation() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        tree.insert("P-003", "c");
        tree.insert("P-001", "a");
        tree.insert("P-002", "b");

        assertEquals("P-002", tree.root().patientId());
        assertEquals("P-001", tree.root().leftId());
        assertEquals("P-003", tree.root().rightId());
        assertTrue(tree.isValidAvl());
    }

    @Test
    void rlCaseUsesRightThenLeftRotation() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        tree.insert("P-001", "a");
        tree.insert("P-003", "c");
        tree.insert("P-002", "b");

        assertEquals("P-002", tree.root().patientId());
        assertEquals("P-001", tree.root().leftId());
        assertEquals("P-003", tree.root().rightId());
        assertTrue(tree.isValidAvl());
    }

    @Test
    void allFourRotationHelpersAreIndependentlyCallable() {
        // LL (right rotation)
        HospitalAVLTree.Node<String> ll = HospitalAVLTree.testNode(
                "P-003", "c",
                HospitalAVLTree.testNode("P-002", "b",
                        HospitalAVLTree.testNode("P-001", "a", null, null, 1), null, 2),
                null, 3);
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        assertEquals("P-002", tree.rotateRight(ll).patientId());

        // RR (left rotation)
        HospitalAVLTree.Node<String> rr = HospitalAVLTree.testNode(
                "P-001", "a", null,
                HospitalAVLTree.testNode("P-002", "b", null,
                        HospitalAVLTree.testNode("P-003", "c", null, null, 1), 2),
                3);
        assertEquals("P-002", tree.rotateLeft(rr).patientId());

        // LR (left, then right)
        HospitalAVLTree.Node<String> lr = HospitalAVLTree.testNode(
                "P-003", "c",
                HospitalAVLTree.testNode("P-001", "a", null,
                        HospitalAVLTree.testNode("P-002", "b", null, null, 1), 2),
                null, 3);
        assertEquals("P-002", tree.rotateLeftRight(lr).patientId());

        // RL (right, then left)
        HospitalAVLTree.Node<String> rl = HospitalAVLTree.testNode(
                "P-001", "a", null,
                HospitalAVLTree.testNode("P-003", "c",
                        HospitalAVLTree.testNode("P-002", "b", null, null, 1), null, 2),
                3);
        assertEquals("P-002", tree.rotateRightLeft(rl).patientId());
    }

    @Test
    void insertRejectsDuplicateIdsAndSearches() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        tree.insert("P-001", "Alice");
        tree.insert("P-002", "Bob");

        assertEquals("Alice", tree.search("P-001").orElseThrow());
        assertTrue(tree.search("P-999").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> tree.insert("P-001", "Again"));
    }

    @Test
    void traversalsReturnTheExpectedOrder() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        for (String id : List.of("P-005", "P-002", "P-008", "P-001", "P-003", "P-007", "P-009")) {
            tree.insert(id, id);
        }

        assertEquals(
                List.of("P-001", "P-002", "P-003", "P-005", "P-007", "P-008", "P-009"),
                tree.inOrder());
        assertEquals("P-005", tree.preOrder().get(0));
        assertEquals(7, tree.postOrder().size());
        assertEquals(7, tree.nodes().size());
    }

    @Test
    void deleteLeafOneChildAndTwoChildCases() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        for (int index = 1; index <= 9; index++) {
            tree.insert(String.format("P-%03d", index), "Patient " + index);
        }

        assertEquals("Patient 4", tree.remove("P-004"));  // two-child
        assertTrue(tree.isValidAvl());
        assertEquals("Patient 2", tree.remove("P-002"));  // two-child
        assertTrue(tree.isValidAvl());
        assertEquals("Patient 1", tree.remove("P-001"));  // leaf
        assertTrue(tree.isValidAvl());
        assertEquals("Patient 9", tree.remove("P-009"));  // leaf
        assertTrue(tree.isValidAvl());
        assertEquals(5, tree.size());

        assertThrows(NoSuchElementException.class, () -> tree.remove("P-404"));
    }

    @Test
    void deletionRebalancesALargeDataset() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        List<String> ids = new ArrayList<>();
        for (int index = 1; index <= 200; index++) {
            String id = String.format("P-%04d", index);
            ids.add(id);
            tree.insert(id, id);
        }
        assertTrue(tree.isValidAvl());

        for (int index = ids.size() - 1; index >= 0; index -= 2) {
            tree.remove(ids.get(index));
            assertTrue(tree.isValidAvl(), "AVL violated after removing " + ids.get(index));
        }
        for (String id : ids) {
            int number = Integer.parseInt(id.substring(2));
            if (number % 2 == 1) {
                assertTrue(tree.search(id).isPresent(), "missing odd id " + id);
            } else {
                assertTrue(tree.search(id).isEmpty(), "even id still present: " + id);
            }
        }
        assertEquals(100, tree.size());
        assertTrue(tree.height() <= 12, "Tree height should stay logarithmic");
    }

    @Test
    void emptySingleAndClearWork() {
        HospitalAVLTree<String> tree = new HospitalAVLTree<>();
        assertTrue(tree.isEmpty());
        assertEquals(0, tree.height());
        assertEquals(0, tree.balanceFactor());
        assertTrue(tree.isValidAvl());
        assertTrue(tree.inOrder().isEmpty());

        tree.insert("P-001", "Only");
        assertEquals(1, tree.height());
        assertEquals(0, tree.balanceFactor());
        assertEquals("Only", tree.remove("P-001"));
        assertTrue(tree.isEmpty());

        tree.insert("P-002", "Clear me");
        tree.clear();
        assertTrue(tree.isEmpty());
    }
}
