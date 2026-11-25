import java.io.*;
import java.util.*;

/**
 * PS 65 - Loan EMI Priority Manager
 * Concepts: PriorityQueue, BST, HashMap (hashing), Sorting, File Handling
 *
 * Tie-breaker: higher priority first; if equal, the earlier submission
 * (smaller sequence number) is processed first (FIFO).
 */
public class LoanEMIManager {

    static final String DATA_FILE = "loan_applications.txt";

    // ---------- Model ----------
    static class LoanApplication {
        String id, name, status;      // status: PENDING / PROCESSED
        long amount;
        int priority;
        long seq;                     // submission order (tie-breaker)

        LoanApplication(String id, String name, long amount, int priority, String status, long seq) {
            this.id = id; this.name = name; this.amount = amount;
            this.priority = priority; this.status = status; this.seq = seq;
        }
        String toFileLine() {
            return id + "|" + name + "|" + amount + "|" + priority + "|" + status + "|" + seq;
        }
        @Override public String toString() {
            return String.format("%-6s | %-12s | %10d | P%-2d | %s", id, name, amount, priority, status);
        }
    }

    // ---------- BST keyed by loan amount (duplicates share a node) ----------
    static class BST {
        class Node {
            long key; List<LoanApplication> apps = new ArrayList<>(); Node left, right;
            Node(long k) { key = k; }
        }
        Node root;

        void insert(LoanApplication a) { root = insert(root, a); }
        private Node insert(Node n, LoanApplication a) {
            if (n == null) { n = new Node(a.amount); n.apps.add(a); return n; }
            if (a.amount < n.key) n.left = insert(n.left, a);
            else if (a.amount > n.key) n.right = insert(n.right, a);
            else n.apps.add(a);
            return n;
        }
        void inOrder(List<LoanApplication> out) { inOrder(root, out); }
        private void inOrder(Node n, List<LoanApplication> out) {
            if (n == null) return;
            inOrder(n.left, out);
            out.addAll(n.apps);
            inOrder(n.right, out);
        }
    }

    // ---------- Manager ----------
    static final Comparator<LoanApplication> QUEUE_ORDER =
        (a, b) -> a.priority != b.priority ? Integer.compare(b.priority, a.priority)
                                           : Long.compare(a.seq, b.seq);

    PriorityQueue<LoanApplication> queue = new PriorityQueue<>(QUEUE_ORDER);
    Map<String, LoanApplication> byId = new HashMap<>();
    BST bst = new BST();
    long nextSeq = 1;
    int nextIdNum = 101;

    void load() {
        File f = new File(DATA_FILE);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] p = line.split("\\|");
                if (p.length != 6) continue;
                try {
                    LoanApplication a = new LoanApplication(p[0], p[1], Long.parseLong(p[2]),
                            Integer.parseInt(p[3]), p[4], Long.parseLong(p[5]));
                    register(a);
                    if (a.status.equals("PENDING")) queue.add(a);
                    nextSeq = Math.max(nextSeq, a.seq + 1);
                    if (a.id.length() > 1) nextIdNum = Math.max(nextIdNum, Integer.parseInt(a.id.substring(1)) + 1);
                } catch (NumberFormatException e) {
                    System.out.println("Skipping corrupt line: " + line);
                }
            }
        } catch (IOException e) {
            System.out.println("Could not read data file: " + e.getMessage());
        }
    }

    void save() {
        List<LoanApplication> all = new ArrayList<>(byId.values());
        all.sort(Comparator.comparingLong(a -> a.seq));
        try (PrintWriter pw = new PrintWriter(new FileWriter(DATA_FILE))) {
            for (LoanApplication a : all) pw.println(a.toFileLine());
        } catch (IOException e) {
            System.out.println("Could not save data: " + e.getMessage());
        }
    }

    private void register(LoanApplication a) { byId.put(a.id, a); bst.insert(a); }

    void submit(String name, long amount, int priority) {
        if (name == null || name.trim().isEmpty() || name.contains("|")) {
            System.out.println("Invalid name."); return;
        }
        if (amount <= 0) { System.out.println("Loan amount must be positive."); return; }
        if (priority <= 0) { System.out.println("Priority must be a positive number."); return; }
        String id = "L" + (nextIdNum++);
        LoanApplication a = new LoanApplication(id, name.trim(), amount, priority, "PENDING", nextSeq++);
        register(a);
        queue.add(a);
        System.out.println("Application received: " + id + " | " + a.name + " | " + amount);
    }

    void search(String id) {
        LoanApplication a = byId.get(id.trim().toUpperCase());
        if (a == null) System.out.println("Application " + id.trim().toUpperCase() + " not found.");
        else System.out.println(a);
    }

    void processNext() {
        LoanApplication a = queue.poll();
        if (a == null) { System.out.println("No pending applications."); return; }
        boolean others = !queue.isEmpty();
        a.status = "PROCESSED";
        System.out.println("Processing " + a.id + " | " + a.name);
        if (others) System.out.println("Application with priority " + a.priority + " is processed first.");
    }

    void display() {
        if (queue.isEmpty()) { System.out.println("No pending applications."); return; }
        List<LoanApplication> pending = new ArrayList<>(queue);
        pending.sort(QUEUE_ORDER);                       // review order
        System.out.println("Pending applications (in review order):");
        pending.forEach(System.out::println);
    }

    void reportByAmount() {
        List<LoanApplication> list = new ArrayList<>();
        bst.inOrder(list);                               // ascending by amount
        System.out.println("Review report - sorted by loan amount (BST in-order):");
        list.forEach(System.out::println);
        if (list.isEmpty()) System.out.println("(no applications)");
    }

    void reportByPriority() {
        List<LoanApplication> list = new ArrayList<>(byId.values());
        list.sort(QUEUE_ORDER.thenComparingLong(a -> a.amount));
        System.out.println("Review report - sorted by priority (high to low):");
        list.forEach(System.out::println);
        if (list.isEmpty()) System.out.println("(no applications)");
    }

    // ---------- Console UI ----------
    public static void main(String[] args) {
        LoanEMIManager m = new LoanEMIManager();
        m.load();
        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.println("\n=== Loan EMI Priority Manager ===");
            System.out.println("1. Submit application   2. Search by ID   3. Process next");
            System.out.println("4. Display pending      5. Report by amount (BST)");
            System.out.println("6. Report by priority   7. Save & exit");
            System.out.print("Choice: ");
            if (!sc.hasNextLine()) { m.save(); break; }
            String c = sc.nextLine().trim();
            switch (c) {
                case "1":
                    System.out.print("Applicant name: "); String name = sc.nextLine();
                    try {
                        System.out.print("Loan amount: ");  long amt = Long.parseLong(sc.nextLine().trim());
                        System.out.print("Priority (higher = more urgent): "); int pr = Integer.parseInt(sc.nextLine().trim());
                        m.submit(name, amt, pr);
                    } catch (NumberFormatException e) { System.out.println("Please enter valid numbers."); }
                    break;
                case "2": System.out.print("Application ID: "); m.search(sc.nextLine()); break;
                case "3": m.processNext(); break;
                case "4": m.display(); break;
                case "5": m.reportByAmount(); break;
                case "6": m.reportByPriority(); break;
                case "7": m.save(); System.out.println("Saved to " + DATA_FILE + ". Goodbye!"); return;
                default: System.out.println("Invalid choice.");
            }
        }
    }
}
