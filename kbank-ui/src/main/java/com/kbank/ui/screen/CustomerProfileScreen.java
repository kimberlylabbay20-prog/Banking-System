package com.kbank.ui.screen;

import com.kbank.ui.ApplicationState;
import com.kbank.ui.MainApp;
import com.kbank.ui.api.ApiException;
import com.kbank.ui.components.Dialogs;
import com.kbank.ui.components.KButton;
import com.kbank.ui.components.PageHeader;
import com.kbank.ui.model.CustomerProfile;
import com.kbank.ui.model.UserSession;
import com.kbank.ui.util.Async;
import com.kbank.ui.util.Formatters;
import com.kbank.ui.util.SubmissionGuard;
import com.kbank.ui.util.UiErrors;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Customer profile screen.
 * <p>
 * Profile fields come from GET /api/customers/me and are written through
 * PUT /api/customers/me. Username, email, role and user status come from
 * GET /api/me and are shown read-only. Only the five fields supported by
 * {@code UpdateCustomerRequest} can be edited; role, status and user id are
 * never editable. The session and JWT are left untouched.
 */
public final class CustomerProfileScreen extends ScrollPane {

    private final CustomerProfileModel model = new CustomerProfileModel();
    private final SubmissionGuard saveGuard = new SubmissionGuard();

    private final VBox page = new VBox(20);

    private final Label usernameValue = new Label("—");
    private final Label emailValue = new Label("—");
    private final Label roleValue = new Label("—");
    private final Label userStatusValue = new Label("—");

    private final Label firstNameValue = new Label("—");
    private final Label middleNameValue = new Label("—");
    private final Label lastNameValue = new Label("—");
    private final Label phoneValue = new Label("—");
    private final Label addressValue = new Label("—");
    private final Label updatedValue = new Label("—");

    private final TextField firstNameField = new TextField();
    private final TextField middleNameField = new TextField();
    private final TextField lastNameField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextArea addressField = new TextArea();

    private final Button saveButton = KButton.primary("Save Changes");
    private final Button resetButton = KButton.outline("Reset");
    private final Label formStatus = new Label();

    private final Label statusLabel = new Label();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Button refreshButton = KButton.outline("Refresh");
    private final Button retryButton = KButton.primary("Retry");

    private boolean loading;
    private boolean saving;
    private boolean justSaved;

    public CustomerProfileScreen() {
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        getStyleClass().add("kb-page-scroll");

        page.getStyleClass().add("kb-page");
        setContent(page);

        page.getChildren().addAll(
                header(),
                identitySection(),
                profileSection(),
                editSection(),
                statusRow());

        load();
    }

    private HBox header() {
        refreshButton.setOnAction(e -> load());

        VBox pageHeader = PageHeader.create(
                "Profile",
                "Review and update the customer details MERIDIAN holds for you.");
        HBox.setHgrow(pageHeader, Priority.ALWAYS);

        HBox header = new HBox(16);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(pageHeader, refreshButton);
        return header;
    }

    private VBox identitySection() {
        VBox section = section("Online banking identity");

        Label hint = new Label(
                "Username, email, role and user status come from MERIDIAN and are read-only. "
                        + "They cannot be changed from this screen.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);

        GridPane grid = grid();
        grid.add(detail("Username", usernameValue), 0, 0);
        grid.add(detail("Email", emailValue), 1, 0);
        grid.add(detail("Role", roleValue), 0, 1);
        grid.add(detail("User status", userStatusValue), 1, 1);

        section.getChildren().addAll(hint, grid);
        return section;
    }

    private VBox profileSection() {
        VBox section = section("Your profile");

        GridPane grid = grid();
        grid.add(detail("First name", firstNameValue), 0, 0);
        grid.add(detail("Middle name", middleNameValue), 1, 0);
        grid.add(detail("Last name", lastNameValue), 2, 0);
        grid.add(detail("Phone", phoneValue), 0, 1);
        grid.add(detail("Address", addressValue), 1, 1);
        grid.add(detail("Last updated", updatedValue), 2, 1);

        section.getChildren().add(grid);
        return section;
    }

    private VBox editSection() {
        VBox section = section("Edit your details");

        Label hint = new Label(
                "First name and last name are required. Middle name, phone and address are optional.");
        hint.getStyleClass().add("kb-muted");
        hint.setWrapText(true);

        GridPane grid = grid();
        grid.add(fieldLabel("First name"), 0, 0);
        grid.add(firstNameField, 1, 0);
        grid.add(fieldLabel("Middle name"), 0, 1);
        grid.add(middleNameField, 1, 1);
        grid.add(fieldLabel("Last name"), 0, 2);
        grid.add(lastNameField, 1, 2);
        grid.add(fieldLabel("Phone"), 0, 3);
        grid.add(phoneField, 1, 3);
        grid.add(fieldLabel("Address"), 0, 4);
        grid.add(addressField, 1, 4);

        firstField(firstNameField, "Enter your first name");
        firstField(middleNameField, "Optional");
        firstField(lastNameField, "Enter your last name");
        firstField(phoneField, "Optional, up to 30 characters");

        addressField.setPromptText("Optional, up to 255 characters");
        addressField.getStyleClass().add("kb-field");
        addressField.setWrapText(true);
        addressField.setPrefRowCount(3);
        addressField.setMaxWidth(Double.MAX_VALUE);

        saveButton.setOnAction(e -> save());
        resetButton.setOnAction(e -> resetForm());

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getChildren().addAll(resetButton, saveButton);

        formStatus.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        formStatus.setWrapText(true);

        section.getChildren().addAll(hint, grid, actions, formStatus);
        return section;
    }

    private HBox statusRow() {
        spinner.setPrefSize(16, 16);
        spinner.getStyleClass().add("kb-busy");

        statusLabel.getStyleClass().addAll("kb-page-status", "kb-status-muted");
        statusLabel.setWrapText(true);

        retryButton.getStyleClass().add("kb-btn-small");
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        retryButton.setOnAction(e -> load());

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().addAll(spinner, statusLabel, retryButton);
        return row;
    }

    private void load() {
        loading = true;
        updateControls();
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        setStatus("Loading your profile…", false);
        setFormStatus("Loading your profile…", false);

        Async.call(this::fetchProfile, this::showProfile, this::showError);
    }

    /**
     * Runs on a worker thread. The profile and the online-banking identity come
     * from separate verified endpoints; neither is inferred from the other.
     */
    private ProfileSnapshot fetchProfile() {
        String token = token();
        CustomerProfile profile = ApplicationState.instance().api().getMyProfile(token);
        UserSession identity = ApplicationState.instance().api().me(token);
        return new ProfileSnapshot(profile, identity);
    }

    private void showProfile(ProfileSnapshot snapshot) {
        loading = false;
        model.loaded(snapshot.profile(), snapshot.identity());
        updateControls();

        if (model.state() == CustomerProfileModel.State.ERROR) {
            renderErrorState(model.errorMessage());
            return;
        }

        retryButton.setVisible(false);
        retryButton.setManaged(false);

        renderIdentity();
        renderProfile();
        populateForm();

        if (justSaved) {
            justSaved = false;
            setFormStatus("Your profile changes were saved.", false);
            setStatus("Profile updated and refreshed from MERIDIAN.", false);
        } else {
            setFormStatus("Edit the fields below, then choose Save Changes.", false);
            setStatus("Your profile is up to date.", false);
        }
    }

    private void showError(ApiException error) {
        if (UiErrors.isSessionExpired(error)) {
            MainApp.handleSessionExpired();
            return;
        }

        loading = false;
        saving = false;
        saveGuard.finish();
        model.failed(UiErrors.message(error));
        updateControls();

        if (justSaved) {
            justSaved = false;
            renderErrorState(model.errorMessage());
            String refreshFailure = "Your profile changes were saved, but the refreshed "
                    + "profile could not be loaded. Please retry.";
            setStatus(refreshFailure, true);
            setFormStatus(refreshFailure, true);
            return;
        }
        renderErrorState(model.errorMessage());
    }

    private void renderErrorState(String message) {
        usernameValue.setText("—");
        emailValue.setText("—");
        roleValue.setText("—");
        userStatusValue.setText("—");
        firstNameValue.setText("—");
        middleNameValue.setText("—");
        lastNameValue.setText("—");
        phoneValue.setText("—");
        addressValue.setText("—");
        updatedValue.setText("—");
        clearForm();

        retryButton.setVisible(true);
        retryButton.setManaged(true);
        setStatus(message, true);
        setFormStatus("Profile details are unavailable until the screen reloads.", true);
    }

    private void renderIdentity() {
        usernameValue.setText(model.username());
        emailValue.setText(model.email());
        roleValue.setText(model.role());
        userStatusValue.setText(model.accountStatus());
    }

    private void renderProfile() {
        CustomerProfile profile = model.profile();
        firstNameValue.setText(profile == null ? "—" : Formatters.nullable(profile.getFirstName()));
        middleNameValue.setText(profile == null ? "—" : Formatters.nullable(profile.getMiddleName()));
        lastNameValue.setText(profile == null ? "—" : Formatters.nullable(profile.getLastName()));
        phoneValue.setText(profile == null ? "—" : Formatters.nullable(profile.getPhone()));
        addressValue.setText(profile == null ? "—" : Formatters.nullable(profile.getAddress()));
        updatedValue.setText(profile == null ? "—" : Formatters.date(profile.getUpdatedAt()));
    }

    private void populateForm() {
        CustomerProfile profile = model.profile();
        firstNameField.setText(profile == null ? "" : safe(profile.getFirstName()));
        middleNameField.setText(profile == null ? "" : safe(profile.getMiddleName()));
        lastNameField.setText(profile == null ? "" : safe(profile.getLastName()));
        phoneField.setText(profile == null ? "" : safe(profile.getPhone()));
        addressField.setText(profile == null ? "" : safe(profile.getAddress()));
    }

    private void clearForm() {
        firstNameField.clear();
        middleNameField.clear();
        lastNameField.clear();
        phoneField.clear();
        addressField.clear();
    }

    private void save() {
        CustomerProfileInput input;
        try {
            input = CustomerProfileInput.validate(
                    firstNameField.getText(),
                    middleNameField.getText(),
                    lastNameField.getText(),
                    phoneField.getText(),
                    addressField.getText());
        } catch (IllegalArgumentException error) {
            setFormStatus(error.getMessage(), true);
            return;
        }

        if (input.matches(model.profile())) {
            setFormStatus("No changes to save.", false);
            return;
        }

        if (!Dialogs.confirm("Save Profile Changes", confirmation(input))) {
            return;
        }
        if (!saveGuard.begin()) {
            return;
        }

        saving = true;
        updateControls();
        setFormStatus("Waiting for MERIDIAN to confirm your changes…", false);
        setStatus("Saving your profile…", false);

        Async.call(
                () -> ApplicationState.instance().api().updateMyProfile(token(), input.toUpdate()),
                updated -> {
                    saveGuard.finish();
                    saving = false;
                    updateControls();
                    justSaved = true;
                    Dialogs.info("Profile Updated",
                            "MERIDIAN confirmed that your profile changes were saved.");
                    load();
                },
                error -> {
                    saveGuard.finish();
                    saving = false;
                    updateControls();
                    if (UiErrors.isSessionExpired(error)) {
                        MainApp.handleSessionExpired();
                        return;
                    }
                    String message = UiErrors.message(error);
                    setFormStatus(message, true);
                    setStatus(message, true);
                    Dialogs.error("Profile Could Not Be Saved", message);
                });
    }

    private void resetForm() {
        if (model.profile() == null) {
            return;
        }
        populateForm();
        setFormStatus("Unsaved changes were discarded.", false);
    }

    private void updateControls() {
        boolean busy = loading || saving;
        boolean editable = !busy && model.state() == CustomerProfileModel.State.READY;

        refreshButton.setDisable(busy);
        retryButton.setDisable(busy);

        firstNameField.setDisable(!editable);
        middleNameField.setDisable(!editable);
        lastNameField.setDisable(!editable);
        phoneField.setDisable(!editable);
        addressField.setDisable(!editable);
        saveButton.setDisable(!editable || saveGuard.isRunning());
        resetButton.setDisable(!editable || saveGuard.isRunning());

        spinner.setVisible(busy);
        spinner.setManaged(busy);
    }

    private void setStatus(String message, boolean error) {
        statusLabel.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        statusLabel.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        statusLabel.setText(message);
    }

    private void setFormStatus(String message, boolean error) {
        formStatus.getStyleClass().removeAll("kb-status-muted", "kb-status-error");
        formStatus.getStyleClass().add(error ? "kb-status-error" : "kb-status-muted");
        formStatus.setText(message);
    }

    private static String confirmation(CustomerProfileInput input) {
        return "Save these profile changes?\n\n"
                + "First name: " + input.firstName()
                + "\nMiddle name: " + dash(input.middleName())
                + "\nLast name: " + input.lastName()
                + "\nPhone: " + dash(input.phone())
                + "\nAddress: " + dash(input.address())
                + "\n\nUsername, email, role and account status cannot be changed here.";
    }

    private static void firstField(TextField field, String prompt) {
        field.getStyleClass().add("kb-field");
        field.setPromptText(prompt);
        field.setMaxWidth(Double.MAX_VALUE);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String dash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private String token() {
        return ApplicationState.instance().token();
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
        grid.setHgap(40);
        grid.setVgap(12);
        return grid;
    }

    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("kb-form-label");
        return label;
    }

    private HBox detail(String label, Label value) {
        value.getStyleClass().add("kb-detail-value");
        value.setWrapText(true);
        Label key = new Label(label);
        key.getStyleClass().add("kb-detail-label");
        HBox box = new HBox(12);
        box.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().addAll(key, value);
        return box;
    }

    private record ProfileSnapshot(CustomerProfile profile, UserSession identity) {
    }
}
