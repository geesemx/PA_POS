package mx.com.bienestarpos.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import mx.com.bienestarpos.dao.impl.SqliteProductDao;
import mx.com.bienestarpos.model.Category;
import mx.com.bienestarpos.model.Subcategory;
import mx.com.bienestarpos.service.ProductService;

import java.util.Locale;

/** Pantalla dedicada para administrar categorías y subcategorías del catálogo. */
public class CategoriesController {
    @FXML private TextField searchField;
    @FXML private TableView<Category> categoriesTable;
    @FXML private TableColumn<Category, String> categoryNameColumn, categoryStateColumn;
    @FXML private TableView<Subcategory> subcategoriesTable;
    @FXML private TableColumn<Subcategory, String> subcategoryNameColumn, subcategoryStateColumn;
    @FXML private Label selectedCategoryLabel, statusLabel;
    @FXML private Button categoryStateButton, subcategoryStateButton;

    private final ProductService service = new ProductService(new SqliteProductDao());

    @FXML private void initialize() {
        mx.com.bienestarpos.service.AccessControlService.require(mx.com.bienestarpos.model.Permission.CATEGORY_WRITE);
        categoryNameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().name()));
        categoryStateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().active() ? "Activa" : "Inactiva"));
        subcategoryNameColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().name()));
        subcategoryStateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().active() ? "Activa" : "Inactiva"));
        categoriesTable.getSelectionModel().selectedItemProperty().addListener((o, old, selected) -> loadSubcategories());
        subcategoriesTable.getSelectionModel().selectedItemProperty().addListener((o, old, selected) -> updateActions(selectedCategory(), selected));
        searchField.textProperty().addListener((o, old, value) -> refresh());
        refresh();
    }

    @FXML private void refresh() {
        try {
            String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
            Long selectedId = selectedCategory() == null ? null : selectedCategory().id();
            var categories = service.allCategories().stream()
                    .filter(c -> query.isBlank() || c.name().toLowerCase(Locale.ROOT).contains(query)
                            || service.allSubcategories(c.id()).stream().anyMatch(s -> s.name().toLowerCase(Locale.ROOT).contains(query)))
                    .toList();
            categoriesTable.setItems(FXCollections.observableArrayList(categories));
            if (selectedId != null) categories.stream().filter(c -> c.id().equals(selectedId)).findFirst().ifPresent(categoriesTable.getSelectionModel()::select);
            else if (!categories.isEmpty()) categoriesTable.getSelectionModel().selectFirst();
            loadSubcategories();
            statusLabel.setText(categories.size() + (categories.size() == 1 ? " categoría" : " categorías"));
        } catch (RuntimeException exception) { showError(exception); }
    }

    @FXML private void newCategory() {
        nameDialog("Nueva categoría", "Nombre de la categoría", null).ifPresent(name -> run(() -> {
            service.saveCategory(new Category(null, name, "", true)); refresh();
        }));
    }

    @FXML private void editCategory() {
        Category category = selectedCategory();
        if (category == null) { showMessage("Selecciona una categoría."); return; }
        if (!category.active()) { showMessage("Reactiva la categoría antes de editarla."); return; }
        nameDialog("Editar categoría", "Nombre de la categoría", category.name()).ifPresent(name -> run(() -> {
            service.saveCategory(new Category(category.id(), name, category.description(), true)); refresh();
        }));
    }

    @FXML private void toggleCategory() {
        Category category = selectedCategory();
        if (category == null) { showMessage("Selecciona una categoría."); return; }
        if (category.active()) {
            if (!confirm("Dar de baja esta categoría también desactiva sus subcategorías y productos relacionados. ¿Continuar?")) return;
            run(() -> service.deactivateCategory(category.id()));
        } else run(() -> service.activateCategory(category.id()));
        refresh();
    }

    @FXML private void newSubcategory() {
        Category category = selectedCategory();
        if (category == null || !category.active()) { showMessage("Selecciona una categoría activa."); return; }
        nameDialog("Nueva subcategoría", "Nombre de la subcategoría", null).ifPresent(name -> run(() -> {
            service.saveSubcategory(new Subcategory(null, category.id(), category.name(), name, "", true)); loadSubcategories();
        }));
    }

    @FXML private void editSubcategory() {
        Category category = selectedCategory(); Subcategory subcategory = selectedSubcategory();
        if (category == null || subcategory == null) { showMessage("Selecciona una subcategoría."); return; }
        if (!subcategory.active()) { showMessage("Reactiva la subcategoría antes de editarla."); return; }
        nameDialog("Editar subcategoría", "Nombre de la subcategoría", subcategory.name()).ifPresent(name -> run(() -> {
            service.saveSubcategory(new Subcategory(subcategory.id(), category.id(), category.name(), name, subcategory.description(), true)); loadSubcategories();
        }));
    }

    @FXML private void toggleSubcategory() {
        Category category = selectedCategory(); Subcategory subcategory = selectedSubcategory();
        if (category == null || subcategory == null) { showMessage("Selecciona una subcategoría."); return; }
        if (subcategory.active()) {
            if (!confirm("¿Dar de baja la subcategoría seleccionada?")) return;
            run(() -> service.deactivateSubcategory(subcategory.id(), category.id()));
        } else run(() -> service.activateSubcategory(subcategory.id(), category.id()));
        loadSubcategories();
    }

    private void loadSubcategories() {
        Category category = selectedCategory();
        subcategoriesTable.getItems().clear();
        if (category == null) { selectedCategoryLabel.setText("Selecciona una categoría"); updateActions(null, null); return; }
        selectedCategoryLabel.setText(category.name() + (category.active() ? "" : " · Inactiva"));
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        subcategoriesTable.setItems(FXCollections.observableArrayList(service.allSubcategories(category.id()).stream()
                .filter(s -> query.isBlank() || s.name().toLowerCase(Locale.ROOT).contains(query)).toList()));
        updateActions(category, selectedSubcategory());
    }

    private void updateActions(Category category, Subcategory subcategory) {
        categoryStateButton.setText(category == null || category.active() ? "Dar de baja" : "Activar");
        subcategoryStateButton.setText(subcategory == null || subcategory.active() ? "Dar de baja" : "Activar");
    }
    private Category selectedCategory() { return categoriesTable.getSelectionModel().getSelectedItem(); }
    private Subcategory selectedSubcategory() { return subcategoriesTable.getSelectionModel().getSelectedItem(); }
    private java.util.Optional<String> nameDialog(String title, String prompt, String initial) {
        TextInputDialog dialog = new TextInputDialog(initial == null ? "" : initial);
        if (categoriesTable.getScene() != null) dialog.initOwner(categoriesTable.getScene().getWindow());
        dialog.setTitle(title); dialog.setHeaderText(null); dialog.setContentText(prompt + ":");
        dialog.getEditor().setPromptText(prompt);
        return dialog.showAndWait().map(String::trim).filter(name -> !name.isBlank()).or(() -> {
            if (dialog.getResult() != null && dialog.getResult().isBlank()) showMessage("El nombre es obligatorio.");
            return java.util.Optional.empty();
        });
    }
    private void run(Runnable action) { try { action.run(); statusLabel.setText("Cambios guardados."); } catch (RuntimeException exception) { showError(exception); } }
    private boolean confirm(String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK);
        if (categoriesTable.getScene() != null) alert.initOwner(categoriesTable.getScene().getWindow());
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }
    private void showMessage(String message) { Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK); if (categoriesTable.getScene() != null) alert.initOwner(categoriesTable.getScene().getWindow()); alert.showAndWait(); }
    private void showError(RuntimeException exception) { statusLabel.setText(exception.getMessage()); Alert alert = new Alert(Alert.AlertType.ERROR, exception.getMessage(), ButtonType.OK); if (categoriesTable.getScene() != null) alert.initOwner(categoriesTable.getScene().getWindow()); alert.setHeaderText("No se pudo actualizar el catálogo"); alert.showAndWait(); }
}
