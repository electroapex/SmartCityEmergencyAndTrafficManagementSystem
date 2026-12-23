package com.smartcity.algorithms;

import com.smartcity.common.utilities.DomainValidation;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Hand-written AVL tree keyed by patient ID.
 *
 * <p>No {@code java.util.TreeMap}, {@code TreeSet} or other built-in balanced
 * tree is used. Balance factor is {@code height(left) - height(right)}. All
 * four rotations exist as separate methods: LL (right), RR (left), LR
 * (left then right), RL (right then left).</p>
 *
 * @param <T> patient data type
 */
public final class HospitalAVLTree<T> {

    public static final class Node<T> {
        private String patientId;
        private T data;
        private Node<T> left;
        private Node<T> right;
        private int height;

        private Node(String patientId, T data) {
            this.patientId = patientId;
            this.data = data;
            this.height = 1;
        }

        public String patientId() {
            return patientId;
        }

        public T data() {
            return data;
        }

        public Node<T> left() {
            return left;
        }

        public Node<T> right() {
            return right;
        }

        public int height() {
            return height;
        }

        public int balanceFactor() {
            return nodeHeight(left) - nodeHeight(right);
        }

        public String leftId() {
            return left == null ? "-" : left.patientId;
        }

        public String rightId() {
            return right == null ? "-" : right.patientId;
        }
    }

    private Node<T> root;
    private int size;

    public Node<T> root() {
        return root;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return root == null;
    }

    public void clear() {
        root = null;
        size = 0;
    }

    public void insert(String patientId, T data) {
        String id = DomainValidation.requireIdentifier(patientId, "patientId");
        Objects.requireNonNull(data, "data");
        if (contains(id)) {
            throw new IllegalArgumentException("Duplicate patient ID: " + id);
        }
        root = insertNode(root, id, data);
        size++;
    }

    public Optional<T> search(String patientId) {
        Node<T> node = find(root, patientId);
        return node == null ? Optional.empty() : Optional.of(node.data);
    }

    public T remove(String patientId) {
        Node<T> node = find(root, patientId);
        if (node == null) {
            throw new NoSuchElementException("Patient not found in AVL tree: " + patientId);
        }
        T data = node.data;
        root = deleteNode(root, patientId);
        size--;
        return data;
    }

    public int height() {
        return nodeHeight(root);
    }

    public int balanceFactor() {
        return balanceFactor(root);
    }

    public List<T> inOrder() {
        List<T> result = new ArrayList<>(size);
        inOrder(root, result::add);
        return List.copyOf(result);
    }

    public List<T> preOrder() {
        List<T> result = new ArrayList<>(size);
        preOrder(root, result::add);
        return List.copyOf(result);
    }

    public List<T> postOrder() {
        List<T> result = new ArrayList<>(size);
        postOrder(root, result::add);
        return List.copyOf(result);
    }

    /**
     * Returns every node in in-order for AVL inspection screens.
     */
    public List<Node<T>> nodes() {
        List<Node<T>> result = new ArrayList<>(size);
        collectNodes(root, result);
        return List.copyOf(result);
    }

    /**
     * Validates ordering, stored heights and the AVL invariant across the tree.
     */
    public boolean isValidAvl() {
        ValidationResult result = validate(root, null, null);
        return result.valid;
    }

    private Node<T> insertNode(Node<T> node, String id, T data) {
        if (node == null) {
            return new Node<>(id, data);
        }
        int comparison = id.compareTo(node.patientId);
        if (comparison < 0) {
            node.left = insertNode(node.left, id, data);
        } else if (comparison > 0) {
            node.right = insertNode(node.right, id, data);
        } else {
            throw new IllegalArgumentException("Duplicate patient ID: " + id);
        }
        updateHeight(node);
        return rebalance(node);
    }

    private Node<T> deleteNode(Node<T> node, String id) {
        if (node == null) {
            return null;
        }
        int comparison = id.compareTo(node.patientId);
        if (comparison < 0) {
            node.left = deleteNode(node.left, id);
        } else if (comparison > 0) {
            node.right = deleteNode(node.right, id);
        } else {
            if (node.left == null) {
                return node.right;
            }
            if (node.right == null) {
                return node.left;
            }
            Node<T> successor = minimum(node.right);
            node.patientId = successor.patientId;
            node.data = successor.data;
            node.right = deleteNode(node.right, successor.patientId);
        }
        updateHeight(node);
        return rebalanceAfterDeletion(node);
    }

    /**
     * Rebalances after insertion using the child's balance factor so nested
     * rotations are handled correctly.
     */
    private Node<T> rebalance(Node<T> node) {
        int balance = balanceFactor(node);
        if (balance > 1) {
            if (balanceFactor(node.left) >= 0) {
                return rotateRight(node);          // LL
            }
            node.left = rotateLeft(node.left);
            return rotateRight(node);              // LR
        }
        if (balance < -1) {
            if (balanceFactor(node.right) <= 0) {
                return rotateLeft(node);           // RR
            }
            node.right = rotateRight(node.right);
            return rotateLeft(node);               // RL
        }
        return node;
    }

    /**
     * Rebalances after deletion using the child's balance factor.
     */
    private Node<T> rebalanceAfterDeletion(Node<T> node) {
        int balance = balanceFactor(node);
        if (balance > 1) {
            if (balanceFactor(node.left) >= 0) {
                return rotateRight(node);          // LL
            }
            node.left = rotateLeft(node.left);
            return rotateRight(node);              // LR
        }
        if (balance < -1) {
            if (balanceFactor(node.right) <= 0) {
                return rotateLeft(node);           // RR
            }
            node.right = rotateRight(node.right);
            return rotateLeft(node);               // RL
        }
        return node;
    }

    /** Builds a small node for rotation unit tests within the algorithms package. */
    static <T> Node<T> testNode(String id, T data, Node<T> left, Node<T> right, int height) {
        Node<T> node = new Node<>(id, data);
        node.left = left;
        node.right = right;
        node.height = height;
        return node;
    }

    /** LL case: right rotation. */
    Node<T> rotateRight(Node<T> pivot) {
        Node<T> left = pivot.left;
        if (left == null) {
            throw new IllegalStateException("Right rotation requires a left child");
        }
        Node<T> transfer = left.right;
        left.right = pivot;
        pivot.left = transfer;
        updateHeight(pivot);
        updateHeight(left);
        return left;
    }

    /** RR case: left rotation. */
    Node<T> rotateLeft(Node<T> pivot) {
        Node<T> right = pivot.right;
        if (right == null) {
            throw new IllegalStateException("Left rotation requires a right child");
        }
        Node<T> transfer = right.left;
        right.left = pivot;
        pivot.right = transfer;
        updateHeight(pivot);
        updateHeight(right);
        return right;
    }

    /** LR case: left rotation on the left child, then right rotation. */
    Node<T> rotateLeftRight(Node<T> pivot) {
        pivot.left = rotateLeft(pivot.left);
        return rotateRight(pivot);
    }

    /** RL case: right rotation on the right child, then left rotation. */
    Node<T> rotateRightLeft(Node<T> pivot) {
        pivot.right = rotateRight(pivot.right);
        return rotateLeft(pivot);
    }

    private static <T> void updateHeight(Node<T> node) {
        node.height = 1 + Math.max(nodeHeight(node.left), nodeHeight(node.right));
    }

    private static <T> int nodeHeight(Node<T> node) {
        return node == null ? 0 : node.height;
    }

    private static <T> int balanceFactor(Node<T> node) {
        return node == null ? 0 : node.balanceFactor();
    }

    private static <T> Node<T> minimum(Node<T> node) {
        Node<T> current = node;
        while (current.left != null) {
            current = current.left;
        }
        return current;
    }

    private boolean contains(String id) {
        return find(root, id) != null;
    }

    private static <T> Node<T> find(Node<T> node, String id) {
        Node<T> current = node;
        while (current != null) {
            int comparison = id.compareTo(current.patientId);
            if (comparison == 0) {
                return current;
            }
            current = comparison < 0 ? current.left : current.right;
        }
        return null;
    }

    private static <T> void inOrder(Node<T> node, Consumer<T> consumer) {
        if (node == null) {
            return;
        }
        inOrder(node.left, consumer);
        consumer.accept(node.data);
        inOrder(node.right, consumer);
    }

    private static <T> void preOrder(Node<T> node, Consumer<T> consumer) {
        if (node == null) {
            return;
        }
        consumer.accept(node.data);
        preOrder(node.left, consumer);
        preOrder(node.right, consumer);
    }

    private static <T> void postOrder(Node<T> node, Consumer<T> consumer) {
        if (node == null) {
            return;
        }
        postOrder(node.left, consumer);
        postOrder(node.right, consumer);
        consumer.accept(node.data);
    }

    private static <T> void collectNodes(Node<T> node, List<Node<T>> result) {
        if (node == null) {
            return;
        }
        collectNodes(node.left, result);
        result.add(node);
        collectNodes(node.right, result);
    }

    private static <T> ValidationResult validate(Node<T> node, String lower, String upper) {
        if (node == null) {
            return new ValidationResult(true, 0);
        }
        if (lower != null && node.patientId.compareTo(lower) <= 0) {
            return new ValidationResult(false, 0);
        }
        if (upper != null && node.patientId.compareTo(upper) >= 0) {
            return new ValidationResult(false, 0);
        }
        ValidationResult left = validate(node.left, lower, node.patientId);
        ValidationResult right = validate(node.right, node.patientId, upper);
        if (!left.valid || !right.valid) {
            return new ValidationResult(false, 0);
        }
        int expectedHeight = 1 + Math.max(left.height, right.height);
        int actualBalance = left.height - right.height;
        boolean valid = node.height == expectedHeight && Math.abs(actualBalance) <= 1;
        return new ValidationResult(valid, expectedHeight);
    }

    private record ValidationResult(boolean valid, int height) {
    }
}
