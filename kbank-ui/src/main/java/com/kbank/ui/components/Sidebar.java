package com.kbank.ui.components;

import java.util.List;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Dark MERIDIAN navigation sidebar with brand header, role-aware navigation
 * entries and current-user footer. The layout supplies labels and callbacks,
 * preserving the existing customer/admin navigation architecture.
 */
public final class Sidebar extends VBox {

    /**
     * One navigation entry: its visible label and the action that swaps the
     * content view.
     */
    public record NavItem(String label, Runnable action) {
    }

    private static final Color NAV_ICON = Color.web("#AEBBD0");
    private static final Color NAV_ICON_ACTIVE = Color.web("#FFFFFF");

    private final ToggleGroup group = new ToggleGroup();
    private final Runnable onLogout;

    public Sidebar(String portalLabel,
                   String roleLabel,
                   String fallbackUsername,
                   String username,
                   List<NavItem> items,
                   Runnable onLogout) {
        this.onLogout = onLogout;
        getStyleClass().add("kb-sidebar");
        setPrefWidth(250);
        setMinWidth(250);
        setMaxWidth(250);

        getChildren().add(brand(portalLabel));
        getChildren().add(spacer(20));
        for (int i = 0; i < items.size(); i++) {
            NavItem item = items.get(i);
            getChildren().add(navButton(item.label(), item.action(), i == 0));
        }

        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);
        getChildren().add(push);

        getChildren().add(footer(fallbackUsername, roleLabel, username));
    }

    private Node brand(String portalLabel) {
        VBox box = new VBox(10);
        box.getChildren().addAll(
                new BrandLockup(Logo.sidebar(), Brand.NAME, portalLabel, true),
                accent());
        return box;
    }

    private Region accent() {
        Region accent = new Region();
        accent.getStyleClass().add("kb-sidebar-accent");
        return accent;
    }

    private ToggleButton navButton(String text, Runnable action, boolean selected) {
        ToggleButton button = new ToggleButton(text);
        button.getStyleClass().add("kb-nav-button");
        button.setToggleGroup(group);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setSelected(selected);
        button.setFocusTraversable(true);
        button.setOnAction(e -> action.run());
        button.setGraphic(iconFor(text, selected));
        button.selectedProperty().addListener((obs, was, isSelected) ->
                button.setGraphic(iconFor(text, isSelected)));
        return button;
    }

    private static Node iconFor(String label, boolean selected) {
        Color color = selected ? NAV_ICON_ACTIVE : NAV_ICON;
        return switch (label) {
            case "Dashboard" -> Icon.DASHBOARD.node(20, color);
            case "My Accounts", "Accounts" -> Icon.WALLET.node(20, color);
            case "Transfer" -> Icon.TRANSFER.node(20, color);
            case "Transactions" -> Icon.TRANSACTIONS.node(20, color);
            case "Profile" -> Icon.PROFILE.node(20, color);
            case "Customers" -> Icon.PROFILE.node(20, color);
            default -> Icon.CARD.node(20, color);
        };
    }

    private Region spacer(double height) {
        Region spacer = new Region();
        spacer.setMinHeight(height);
        return spacer;
    }

    private VBox footer(String fallbackUsername, String roleLabel, String username) {
        VBox box = new VBox(3);
        box.getStyleClass().add("kb-sidebar-footer");
        box.setMaxWidth(Double.MAX_VALUE);

        Label name = new Label(username == null || username.isBlank() ? fallbackUsername : username);
        name.getStyleClass().add("kb-sidebar-username");
        name.setWrapText(true);

        Label role = new Label(roleLabel);
        role.getStyleClass().add("kb-sidebar-role");

        box.getChildren().addAll(name, role);

        Button logout = KButton.outline("Log Out");
        logout.getStyleClass().add("kb-logout-button");
        logout.setGraphic(Icon.LOGOUT.node(17, NAV_ICON));
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setOnAction(e -> onLogout.run());

        box.getChildren().add(logout);
        return box;
    }
}
