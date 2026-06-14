# ✦ Expense Splitter GUI

A single-file Java Swing desktop application for splitting shared expenses among a group of people. It calculates each member's net balance and generates the minimum set of transactions needed to settle all debts.

---

## Features

- **Group Setup** — Name your group on launch via a clean modal dialog
- **Member Management** — Add members dynamically; duplicate detection built in
- **Expense Tracking** — Log expenses with description, amount, payer, and a flexible split selection
- **Settlement Engine** — Computes net balances and generates the minimum transactions to settle all debts
- **Group Summary** — At-a-glance view of group name, members, total spent, and expense count
- **Dark UI Theme** — GitHub-inspired dark color palette built entirely with Java Swing (no external UI library)

---

## Screenshots / UI Overview

| Tab | Description |
|---|---|
| 👥 Members | Add group members; displayed in a numbered list |
| 💸 Expenses | Form to log expenses with payer and split checkboxes; history table below |
| 📊 Summary | Live summary card showing group stats |
| ⚖️ Settlements | On-demand balance calculation and settlement transactions |

---

## Project Structure

```
ExpenseSplitter/
└── ExpenseSplitterGUI.java   # Single source file containing all classes
```

### Classes inside `ExpenseSplitterGUI.java`

| Class | Role |
|---|---|
| `Expense` | Domain model — stores description, amount, payer, and split members |
| `Group` | Core logic — manages members, expenses, balance calculation, and settlement generation |
| `ExpenseSplitterGUI` | Main Swing JFrame — all tabs, widgets, and event handlers |
| `MemberRenderer` | Inner class — custom cell renderer for the members JList |

---

## How It Works

### Balance Calculation

For each expense, the payer's balance is credited the full amount and each person in the split list is debited their equal share:

```
share = amount / number of people in split
payer balance  += amount
each member balance -= share
```

### Settlement Algorithm

After calculating net balances:
1. Members with a positive balance are **creditors** (they are owed money)
2. Members with a negative balance are **debtors** (they owe money)
3. A greedy two-pointer approach iterates through both lists, generating the minimum number of transactions to bring all balances to zero

---

## Requirements

- Java 8 or higher (uses standard `javax.swing` and `java.awt` — no third-party dependencies)

---

## Build & Run

### Compile

```bash
javac ExpenseSplitterGUI.java
```

### Run

```bash
java ExpenseSplitterGUI
```

---

## Usage Guide

1. **Launch** the app — a dialog prompts you to enter a group name
2. Go to the **👥 Members** tab and add all participants
3. Go to the **💸 Expenses** tab:
   - Enter a description and amount
   - Select who paid
   - Check the members this expense should be split among
   - Click **Add Expense**
4. Go to the **📊 Summary** tab to see the overall group stats
5. Go to the **⚖️ Settlements** tab and click **Calculate Settlements** to see:
   - Each member's net balance (who gets back money vs. who owes)
   - The exact transactions needed to settle all debts

---

## Example

**Members:** Alice, Bob, Carol

| Expense | Paid By | Amount | Split Among |
|---|---|---|---|
| Dinner | Alice | Rs. 900 | Alice, Bob, Carol |
| Taxi | Bob | Rs. 300 | Bob, Carol |

**Net Balances:**
```
Alice  →  gets back Rs.600.00
Bob    →  gets back Rs.50.00
Carol  →  owes Rs.650.00
```

**Settlement:**
```
Carol  →  pays Rs.600.00  →  Alice
Carol  →  pays Rs.50.00   →  Bob
✔  All debts settled!
```

---

## License

This project is open source and available under the [MIT License](LICENSE).
