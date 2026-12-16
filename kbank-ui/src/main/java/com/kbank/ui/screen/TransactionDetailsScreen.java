package com.kbank.ui.screen;

import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.AdminTransaction;
import com.kbank.ui.util.Formatters;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Map;

/**
 * Read-only transaction details for a transaction already loaded from
 * GET /api/admin/transactions. No edit, delete, reverse or create actions.
 */
public final class TransactionDetailsScreen extends VBox {

    private final AdminTransaction transaction;
    private final Map<Long, String> accountNumbers;
    private final Runnable onBack;

    public TransactionDetailsScreen(AdminTransaction transaction,
                                    Map<Long, String> accountNumbers,
                                    Runnable onBack) {
        this.transaction = transaction;
        this.accountNumbers = accountNumbers;
        this.onBack = onBack;
        getStyleClass().add("kb-page");

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        Button back = KButton.outline("Back to Transactions");
        back.setOnAction(e -> onBack.run());

        VBox pageHeader = PageHeader.create("Transaction Details", transaction.getReferenceNumber());
        HBox.setHgrow(pageHeader, Priority.ALWAYS);
        header.getChildren().addAll(back, pageHeader);

        VBox content = new VBox(20);

        VBox transactionSection = section("Transaction");
        GridPane transactionGrid = grid();
        transactionGrid.add(detail("Reference Number", transaction.getReferenceNumber()), 0, 0);
        transactionGrid.add(detail("Transaction Type", transaction.getTransactionType()), 1, 0);
        transactionGrid.add(detail("Account", accountNumber(transaction.getAccountId())), 2, 0);
        transactionGrid.add(detail("Related Account", relatedAccountNumber()), 0, 1);
        transactionGrid.add(detail("Date/Time", Formatters.date(transaction.getCreatedAt())), 1, 1);
        transactionSection.getChildren().add(transactionGrid);

        VBox balanceSection = section("Balances");
        GridPane balanceGrid = grid();
        balanceGrid.add(detail("Amount", amount(transaction)), 0, 0);
        balanceGrid.add(detail("Balance Before", money(transaction.getBalanceBefore())), 1, 0);
        balanceGrid.add(detail("Balance After", money(transaction.getBalanceAfter())), 2, 0);
        balanceSection.getChildren().add(balanceGrid);

        VBox descriptionSection = section("Description");
        Label description = new Label(Formatters.nullable(transaction.getDescription()));
        description.getStyleClass().add("kb-detail-value");
        description.setWrapText(true);
        descriptionSection.getChildren().add(description);

        Label note = new Label("Transactions are read-only. They cannot be edited, deleted, reversed or recreated.");
        note.getStyleClass().add("kb-muted");
        note.setWrapText(true);

        content.getChildren().addAll(transactionSection, balanceSection, descriptionSection, note);
        getChildren().addAll(header, content);
    }

    private String accountNumber(Long accountId) {
        if (accountId == null) {
            return "-";
        }
        return accountNumbers.getOrDefault(accountId, "#" + accountId);
    }

    private String relatedAccountNumber() {
        return transaction.getRelatedAccountId() == null
                ? "None"
                : accountNumber(transaction.getRelatedAccountId());
    }

    private VBox section(String title) {
        VBox box = new VBox(14);
        box.getStyleClass().add("kb-section");
        Label heading = new Label(title);
        heading.getStyleClass().add("kb-section-title");
        box.getChildren().add(heading);
        return box;
    }

    private GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(48);
        grid.setVgap(12);
        return grid;
    }

    private HBox detail(String label, String value) {
        Label current = new Label(value == null || value.isBlank() ? "-" : value);
        current.getStyleClass().add("kb-detail-value");
        return detail(label, current);
    }

    private HBox detail(String label, javafx.scene.Node value) {
        Label key = new Label(label);
        key.getStyleClass().add("kb-detail-label");
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(key, value);
        return box;
    }

    private Label amount(AdminTransaction transaction) {
        Label label = new Label("PHP " + Formatters.signedMoney(transaction.getAmount()));
        label.getStyleClass().add("kb-money");
        label.getStyleClass().add(transaction.isCredit() ? "kb-money-credit" : "kb-money-debit");
        return label;
    }

    private Label money(java.math.BigDecimal value) {
        Label label = new Label("PHP " + Formatters.money(value));
        label.getStyleClass().add("kb-money");
        return label;
    }
}
