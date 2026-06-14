import java.util.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Frame;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;

// ─────────────────────────────────────────────
//  ORIGINAL DOMAIN CLASSES  (unchanged logic)
// ─────────────────────────────────────────────

class Expense {
    private String description;
    private double amount;
    private String paidBy;
    private List<String> splitAmong;

    public Expense(String description, double amount, String paidBy, List<String> splitAmong) {
        this.description = description;
        this.amount      = amount;
        this.paidBy      = paidBy;
        this.splitAmong  = new ArrayList<>(splitAmong);
    }

    public String getDescription()       { return description; }
    public double getAmount()            { return amount; }
    public String getPaidBy()            { return paidBy; }
    public List<String> getSplitAmong() { return splitAmong; }

    @Override
    public String toString() {
        return String.format("  %-20s | Paid by: %-10s | Amount: Rs.%-8.2f | Split among: %s",
                description, paidBy, amount, splitAmong);
    }
}

class Group {
    private String groupName;
    private List<String> members;
    private List<Expense> expenses;

    public Group(String groupName) {
        this.groupName = groupName;
        this.members   = new ArrayList<>();
        this.expenses  = new ArrayList<>();
    }

    /** Returns true on success, false if duplicate */
    public boolean addMember(String name) {
        if (!members.contains(name)) { members.add(name); return true; }
        return false;
    }

    /** Returns null on success, error message otherwise */
    public String addExpense(String description, double amount, String paidBy, List<String> splitAmong) {
        if (!members.contains(paidBy))
            return "Payer '" + paidBy + "' is not in the group.";
        for (String m : splitAmong)
            if (!members.contains(m))
                return "Member '" + m + "' in split list is not in the group.";
        expenses.add(new Expense(description, amount, paidBy, splitAmong));
        return null;
    }

    public Map<String, Double> calculateBalances() {
        Map<String, Double> balance = new LinkedHashMap<>();
        for (String m : members) balance.put(m, 0.0);
        for (Expense e : expenses) {
            double share = e.getAmount() / e.getSplitAmong().size();
            balance.put(e.getPaidBy(), balance.get(e.getPaidBy()) + e.getAmount());
            for (String m : e.getSplitAmong())
                balance.put(m, balance.get(m) - share);
        }
        return balance;
    }

    /** Returns settlement lines exactly as the original CLI printed them */
    public List<String> getSettlementLines() {
        Map<String, Double> balance = calculateBalances();
        List<String> lines = new ArrayList<>();

        lines.add("── Net Balances ──────────────────────────");
        for (Map.Entry<String, Double> entry : balance.entrySet()) {
            String status = entry.getValue() >= 0
                    ? "gets back Rs." + String.format("%.2f", entry.getValue())
                    : "owes Rs."      + String.format("%.2f", Math.abs(entry.getValue()));
            lines.add(entry.getKey() + "  →  " + status);
        }

        List<Map.Entry<String, Double>> creditors = new ArrayList<>();
        List<Map.Entry<String, Double>> debtors   = new ArrayList<>();
        for (Map.Entry<String, Double> entry : balance.entrySet()) {
            if (entry.getValue() >  0.001) creditors.add(entry);
            else if (entry.getValue() < -0.001) debtors.add(entry);
        }

        lines.add("");
        lines.add("── Settlement Transactions ───────────────");
        int ci = 0, di = 0;
        double[] cAmt = creditors.stream().mapToDouble(Map.Entry::getValue).toArray();
        double[] dAmt = debtors.stream().mapToDouble(e -> Math.abs(e.getValue())).toArray();

        while (ci < creditors.size() && di < debtors.size()) {
            double pay = Math.min(cAmt[ci], dAmt[di]);
            lines.add(String.format("%s  →  pays Rs.%.2f  →  %s",
                    debtors.get(di).getKey(), pay, creditors.get(ci).getKey()));
            cAmt[ci] -= pay; dAmt[di] -= pay;
            if (cAmt[ci] < 0.001) ci++;
            if (dAmt[di] < 0.001) di++;
        }
        if (ci >= creditors.size() && di >= debtors.size())
            lines.add("\n✔  All debts settled!");
        return lines;
    }

    public double getTotalSpent() { return expenses.stream().mapToDouble(Expense::getAmount).sum(); }
    public List<String>  getMembers()  { return members; }
    public List<Expense> getExpenses() { return expenses; }
    public String        getGroupName(){ return groupName; }
}

// ─────────────────────────────────────────────
//  GUI FRONT-END
// ─────────────────────────────────────────────

public class ExpenseSplitterGUI extends JFrame {

    // ── palette ──────────────────────────────
    private static final Color BG       = new Color(13,  17,  23);
    private static final Color PANEL    = new Color(22,  27,  34);
    private static final Color CARD     = new Color(30,  37,  48);
    private static final Color BORDER   = new Color(48,  54,  68);
    private static final Color ACCENT   = new Color(88, 166, 255);
    private static final Color GREEN    = new Color(63, 185, 80);
    private static final Color RED_CLR  = new Color(248, 81,  73);
    private static final Color YELLOW   = new Color(210,153,  34);
    private static final Color FG       = new Color(230,237,243);
    private static final Color FG_DIM   = new Color(139,148,158);
    private static final Font  MONO     = new Font("Monospaced", Font.PLAIN, 13);
    private static final Font  TITLE    = new Font("SansSerif", Font.BOLD,  22);
    private static final Font  LABEL    = new Font("SansSerif", Font.PLAIN, 13);
    private static final Font  BOLD_LBL = new Font("SansSerif", Font.BOLD,  13);

    private Group group;

    // tabs
    private JTabbedPane tabs;

    // members tab
    private JTextField memberField;
    private DefaultListModel<String> memberListModel;
    private JList<String> memberList;

    // expenses tab
    private JTextField descField, amtField;
    private JComboBox<String> paidByCombo;
    private JPanel splitCheckPanel;
    private Map<String, JCheckBox> splitChecks = new LinkedHashMap<>();
    private DefaultTableModel expenseTableModel;

    // settlements tab
    private JTextArea settlementArea;

    // summary tab
    private JLabel summGroupName, summMembers, summTotal, summCount;

    public ExpenseSplitterGUI() {
        askGroupName();
    }

    private void askGroupName() {
        JDialog dlg = new JDialog((Frame) null, "Expense Splitter – New Group", true);
        dlg.setUndecorated(true);
        dlg.setSize(420, 260);
        dlg.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(PANEL);
        root.setBorder(BorderFactory.createLineBorder(ACCENT, 2));

        // header
        JLabel hdr = new JLabel("  ✦  EXPENSE SPLITTER", SwingConstants.LEFT);
        hdr.setFont(TITLE);
        hdr.setForeground(ACCENT);
        hdr.setBorder(new EmptyBorder(22, 24, 4, 0));
        hdr.setOpaque(true);
        hdr.setBackground(PANEL);
        root.add(hdr, BorderLayout.NORTH);

        JPanel body = new JPanel(new GridBagLayout());
        body.setBackground(PANEL);
        body.setBorder(new EmptyBorder(10, 24, 10, 24));

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 0, 6, 0);
        g.fill   = GridBagConstraints.HORIZONTAL;
        g.gridx  = 0; g.gridy = 0; g.weightx = 1;

        JLabel lbl = styled(new JLabel("Enter a name for your group:"), FG_DIM, LABEL);
        body.add(lbl, g);

        g.gridy++;
        JTextField gf = styledField();
        gf.setFont(new Font("SansSerif", Font.BOLD, 15));
        body.add(gf, g);

        g.gridy++;
        JButton ok = accentButton("Create Group →");
        body.add(ok, g);

        root.add(body, BorderLayout.CENTER);
        dlg.setContentPane(root);

        ActionListener create = e -> {
            String name = gf.getText().trim();
            if (name.isEmpty()) { gf.setBackground(new Color(60, 30, 30)); return; }
            group = new Group(name);
            dlg.dispose();
            buildUI();
        };
        ok.addActionListener(create);
        gf.addActionListener(create);

        dlg.setVisible(true);
    }

    // ── main frame ───────────────────────────
    private void buildUI() {
        setTitle("Expense Splitter  ·  " + group.getGroupName());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(880, 600);
        setLocationRelativeTo(null);
        setBackground(BG);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG);

        // top bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PANEL);
        topBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        JLabel appTitle = new JLabel("  ✦  EXPENSE SPLITTER  ·  " + group.getGroupName().toUpperCase());
        appTitle.setFont(TITLE);
        appTitle.setForeground(ACCENT);
        appTitle.setBorder(new EmptyBorder(14, 16, 14, 0));
        topBar.add(appTitle, BorderLayout.WEST);
        root.add(topBar, BorderLayout.NORTH);

        tabs = new JTabbedPane(JTabbedPane.LEFT);
        tabs.setBackground(PANEL);
        tabs.setForeground(FG);
        tabs.setFont(BOLD_LBL);
        tabs.setBorder(null);

        tabs.addTab("👥  Members",      buildMembersTab());
        tabs.addTab("💸  Expenses",     buildExpensesTab());
        tabs.addTab("📊  Summary",      buildSummaryTab());
        tabs.addTab("⚖️   Settlements", buildSettlementsTab());

        UIManager.put("TabbedPane.selected",           CARD);
        UIManager.put("TabbedPane.background",         PANEL);
        UIManager.put("TabbedPane.foreground",         FG);
        UIManager.put("TabbedPane.selectedForeground", ACCENT);
        UIManager.put("TabbedPane.contentBorderInsets",new Insets(0,0,0,0));

        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);
        setVisible(true);
    }

    // ── Members tab ──────────────────────────
    private JPanel buildMembersTab() {
        JPanel p = card();
        p.setLayout(new BorderLayout(0, 16));

        // input row
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row.setOpaque(false);
        memberField = styledField();
        memberField.setPreferredSize(new Dimension(220, 36));
        memberField.setToolTipText("Member name");
        JButton addBtn = accentButton("+ Add Member");
        row.add(label("Member name:"));
        row.add(memberField);
        row.add(addBtn);
        p.add(row, BorderLayout.NORTH);

        // list
        memberListModel = new DefaultListModel<>();
        memberList = new JList<>(memberListModel);
        memberList.setBackground(BG);
        memberList.setForeground(FG);
        memberList.setFont(MONO);
        memberList.setSelectionBackground(ACCENT);
        memberList.setSelectionForeground(BG);
        memberList.setBorder(new EmptyBorder(6, 8, 6, 8));
        memberList.setCellRenderer(new MemberRenderer());
        JScrollPane sp = darkScroll(memberList);
        p.add(sp, BorderLayout.CENTER);

        // status
        JLabel status = dimLabel("");
        p.add(status, BorderLayout.SOUTH);

        ActionListener act = e -> {
            String name = memberField.getText().trim();
            if (name.isEmpty()) return;
            if (group.addMember(name)) {
                memberListModel.addElement(name);
                refreshSplitPanel();
                refreshPaidByCombo();
                refreshSummary();
                status.setText("✔ '" + name + "' added.");
                status.setForeground(GREEN);
            } else {
                status.setText("⚠ '" + name + "' already exists.");
                status.setForeground(YELLOW);
            }
            memberField.setText("");
        };
        addBtn.addActionListener(act);
        memberField.addActionListener(act);

        return p;
    }

    // ── Expenses tab ─────────────────────────
    private JPanel buildExpensesTab() {
        JPanel p = card();
        p.setLayout(new BorderLayout(0, 14));

        // ── input form ──
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 8, 5, 8);
        g.anchor = GridBagConstraints.WEST;

        // row 0
        g.gridx = 0; g.gridy = 0; form.add(label("Description:"), g);
        g.gridx = 1; descField = styledField(); descField.setPreferredSize(new Dimension(200, 32));
        form.add(descField, g);

        g.gridx = 2; form.add(label("Amount (Rs.):"), g);
        g.gridx = 3; amtField = styledField(); amtField.setPreferredSize(new Dimension(110, 32));
        form.add(amtField, g);

        // row 1
        g.gridx = 0; g.gridy = 1; form.add(label("Paid by:"), g);
        g.gridx = 1; paidByCombo = styledCombo(); paidByCombo.setPreferredSize(new Dimension(200, 32));
        form.add(paidByCombo, g);

        // row 2 – split checkboxes
        g.gridx = 0; g.gridy = 2; form.add(label("Split among:"), g);
        g.gridx = 1; g.gridwidth = 3;
        splitCheckPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        splitCheckPanel.setOpaque(false);
        JButton allBtn  = ghostButton("Select All");
        JButton noneBtn = ghostButton("None");
        splitCheckPanel.add(allBtn);
        splitCheckPanel.add(noneBtn);
        form.add(splitCheckPanel, g);
        g.gridwidth = 1;

        // row 3 – submit
        g.gridx = 0; g.gridy = 3; g.gridwidth = 4; g.fill = GridBagConstraints.NONE;
        JButton addExpBtn = accentButton("Add Expense");
        form.add(addExpBtn, g);

        JLabel expStatus = dimLabel("");
        g.gridy = 4; form.add(expStatus, g);

        p.add(bordered(form, "New Expense"), BorderLayout.NORTH);

        // ── expense table ──
        String[] cols = {"#", "Description", "Paid By", "Amount (Rs.)", "Split Among"};
        expenseTableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tbl = new JTable(expenseTableModel);
        styleTable(tbl);
        p.add(darkScroll(tbl), BorderLayout.CENTER);

        // listeners
        allBtn.addActionListener(e  -> splitChecks.values().forEach(cb -> cb.setSelected(true)));
        noneBtn.addActionListener(e -> splitChecks.values().forEach(cb -> cb.setSelected(false)));

        addExpBtn.addActionListener(e -> {
            String desc = descField.getText().trim();
            String amtTxt = amtField.getText().trim();
            if (desc.isEmpty() || amtTxt.isEmpty()) {
                expStatus.setText("⚠ Fill description and amount.");
                expStatus.setForeground(YELLOW); return;
            }
            double amt;
            try { amt = Double.parseDouble(amtTxt); }
            catch (NumberFormatException ex) {
                expStatus.setText("⚠ Invalid amount."); expStatus.setForeground(RED_CLR); return;
            }
            String paidBy = (String) paidByCombo.getSelectedItem();
            if (paidBy == null) {
                expStatus.setText("⚠ Add members first."); expStatus.setForeground(YELLOW); return;
            }
            List<String> split = new ArrayList<>();
            splitChecks.forEach((name, cb) -> { if (cb.isSelected()) split.add(name); });
            if (split.isEmpty()) {
                expStatus.setText("⚠ Select at least one person to split."); expStatus.setForeground(YELLOW); return;
            }
            String err = group.addExpense(desc, amt, paidBy, split);
            if (err != null) {
                expStatus.setText("⚠ " + err); expStatus.setForeground(RED_CLR); return;
            }
            expenseTableModel.addRow(new Object[]{
                expenseTableModel.getRowCount() + 1, desc, paidBy,
                String.format("%.2f", amt), String.join(", ", split)
            });
            expStatus.setText("✔ Expense added."); expStatus.setForeground(GREEN);
            descField.setText(""); amtField.setText("");
            splitChecks.values().forEach(cb -> cb.setSelected(false));
            refreshSummary();
        });

        return p;
    }

    // ── Summary tab ──────────────────────────
    private JPanel buildSummaryTab() {
        JPanel p = card();
        p.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(10, 18, 10, 18);
        g.anchor = GridBagConstraints.WEST;
        g.fill   = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;

        summGroupName = bigValue("—");
        summMembers   = bigValue("—");
        summTotal     = bigValue("—");
        summCount     = bigValue("—");

        int row = 0;
        g.gridy = row++;
        JLabel hdr = new JLabel("Group Summary");
        hdr.setFont(new Font("SansSerif", Font.BOLD, 18));
        hdr.setForeground(ACCENT);
        p.add(hdr, g);

        addSummRow(p, g, row++, "Group Name",     summGroupName);
        addSummRow(p, g, row++, "Members",         summMembers);
        addSummRow(p, g, row++, "Total Spent",     summTotal);
        addSummRow(p, g, row++, "Number of Expenses", summCount);

        // filler
        g.gridy = row; g.weighty = 1;
        p.add(new JLabel(), g);

        refreshSummary();
        return p;
    }

    private void addSummRow(JPanel p, GridBagConstraints g, int row, String title, JLabel val) {
        g.gridy = row;
        g.gridx = 0; g.weightx = 0; p.add(dimLabel(title + ":"), g);
        g.gridx = 1; g.weightx = 1; p.add(val, g);
    }

    private void refreshSummary() {
        if (group == null) return;
        summGroupName.setText(group.getGroupName());
        summMembers  .setText(group.getMembers().isEmpty() ? "None" : String.join(", ", group.getMembers()));
        summTotal    .setText("Rs." + String.format("%.2f", group.getTotalSpent()));
        summCount    .setText(String.valueOf(group.getExpenses().size()));
    }

    // ── Settlements tab ───────────────────────
    private JPanel buildSettlementsTab() {
        JPanel p = card();
        p.setLayout(new BorderLayout(0, 12));

        JButton calcBtn = accentButton("⚖  Calculate Settlements");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.setOpaque(false);
        top.add(calcBtn);
        p.add(top, BorderLayout.NORTH);

        settlementArea = new JTextArea();
        settlementArea.setEditable(false);
        settlementArea.setBackground(BG);
        settlementArea.setForeground(FG);
        settlementArea.setFont(MONO);
        settlementArea.setBorder(new EmptyBorder(10, 12, 10, 12));
        settlementArea.setText("  Press the button above to calculate settlements.");
        p.add(darkScroll(settlementArea), BorderLayout.CENTER);

        calcBtn.addActionListener(e -> {
            if (group.getExpenses().isEmpty()) {
                settlementArea.setForeground(YELLOW);
                settlementArea.setText("  No expenses recorded yet.");
                return;
            }
            List<String> lines = group.getSettlementLines();
            settlementArea.setForeground(FG);
            settlementArea.setText(String.join("\n  ", lines));
        });

        return p;
    }

    // ── helpers ──────────────────────────────

    private void refreshSplitPanel() {
        // remove old checkboxes, keep the first two buttons (All/None)
        Component[] comps = splitCheckPanel.getComponents();
        for (int i = comps.length - 1; i >= 2; i--)
            splitCheckPanel.remove(comps[i]);
        splitChecks.clear();
        for (String m : group.getMembers()) {
            JCheckBox cb = new JCheckBox(m);
            cb.setBackground(CARD);
            cb.setForeground(FG);
            cb.setFont(LABEL);
            splitChecks.put(m, cb);
            splitCheckPanel.add(cb);
        }
        splitCheckPanel.revalidate();
        splitCheckPanel.repaint();
    }

    private void refreshPaidByCombo() {
        paidByCombo.removeAllItems();
        for (String m : group.getMembers()) paidByCombo.addItem(m);
    }

    // ── widget factories ─────────────────────

    private JPanel card() {
        JPanel p = new JPanel();
        p.setBackground(CARD);
        p.setBorder(new EmptyBorder(18, 18, 18, 18));
        return p;
    }

    private JPanel bordered(JComponent inner, String title) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER, 1), "  " + title + "  ");
        tb.setTitleColor(ACCENT);
        tb.setTitleFont(BOLD_LBL);
        wrap.setBorder(tb);
        wrap.add(inner, BorderLayout.CENTER);
        return wrap;
    }

    private JTextField styledField() {
        JTextField f = new JTextField();
        f.setBackground(BG);
        f.setForeground(FG);
        f.setCaretColor(ACCENT);
        f.setFont(LABEL);
        f.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(4, 8, 4, 8)));
        return f;
    }

    private JComboBox<String> styledCombo() {
        JComboBox<String> c = new JComboBox<>();
        c.setBackground(BG);
        c.setForeground(FG);
        c.setFont(LABEL);
        ((JLabel) c.getRenderer()).setBackground(BG);
        return c;
    }

    private JButton accentButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(ACCENT);
        b.setForeground(BG);
        b.setFont(BOLD_LBL);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(8, 18, 8, 18));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(new Color(120,190,255)); }
            public void mouseExited (MouseEvent e) { b.setBackground(ACCENT); }
        });
        return b;
    }

    private JButton ghostButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(PANEL);
        b.setForeground(FG_DIM);
        b.setFont(LABEL);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(4, 10, 4, 10)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JLabel label(String txt) {
        JLabel l = new JLabel(txt);
        l.setForeground(FG);
        l.setFont(LABEL);
        return l;
    }

    private JLabel dimLabel(String txt) {
        JLabel l = new JLabel(txt);
        l.setForeground(FG_DIM);
        l.setFont(LABEL);
        return l;
    }

    private JLabel bigValue(String txt) {
        JLabel l = new JLabel(txt);
        l.setForeground(FG);
        l.setFont(new Font("SansSerif", Font.BOLD, 15));
        return l;
    }

    private <T extends JLabel> T styled(T l, Color fg, Font f) {
        l.setForeground(fg); l.setFont(f); return l;
    }

    private JScrollPane darkScroll(Component c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBackground(BG);
        sp.setBorder(BorderFactory.createLineBorder(BORDER));
        sp.getViewport().setBackground(BG);
        return sp;
    }

    private void styleTable(JTable t) {
        t.setBackground(BG);
        t.setForeground(FG);
        t.setFont(MONO);
        t.setGridColor(BORDER);
        t.setRowHeight(26);
        t.getTableHeader().setBackground(PANEL);
        t.getTableHeader().setForeground(ACCENT);
        t.getTableHeader().setFont(BOLD_LBL);
        t.setSelectionBackground(new Color(50, 80, 120));
        t.setSelectionForeground(FG);
    }

    // ── Member list cell renderer ─────────────
    private class MemberRenderer extends DefaultListCellRenderer {
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int idx, boolean sel, boolean focus) {
            JLabel l = (JLabel) super.getListCellRendererComponent(list, value, idx, sel, focus);
            l.setText("  " + (idx + 1) + ".  " + value);
            l.setBackground(sel ? ACCENT : (idx % 2 == 0 ? BG : PANEL));
            l.setForeground(sel ? BG : FG);
            l.setFont(MONO);
            l.setBorder(new EmptyBorder(4, 4, 4, 4));
            return l;
        }
    }

    // ── Entry point ──────────────────────────
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(ExpenseSplitterGUI::new);
    }
}