package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

class DialogsTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void theExtensionIsAddedToTheWholeName() {
        assertEquals(this.folder.resolve("v1.2.png"), Dialogs.withExtension(this.folder.resolve("v1.2"), "png"));
    }

    @Test
    void filesAreFoundInUpperAndLowerCase() {
        assertEquals(List.of("*.jpg", "*.JPG", "*.png", "*.PNG"), Dialogs.anyCasePatterns(List.of("jpg", "png")));
    }

    @Test
    void messagesAppearAlthoughTheirAreaIsHidden() throws Exception {
        final var stage = FxThread.call(() -> {
            final var window = new MainWindow(this.folder);
            final var shown = window.show();
            final var dialogs = new Dialogs(window.lookup(".library"));
            window.viewModel().libraryVisibleProperty().set(false);
            dialogs.show(AlertType.ERROR, "title", "header", "text");
            return shown;
        });
        OpenDialog.press("OK");
        FxThread.run(stage::close);
    }

    @Test
    void theQualityIsRoundedToWholePercents() throws Exception {
        FxThread.run(() -> {
            final var pane = new QualityPane(0.9);
            final var slider = (Slider) pane.lookup("#qualitySlider");
            final var label = (Label) pane.lookup("#qualityLabel");
            assertEquals(0.9, pane.getQuality(), 1e-9);
            assertEquals("90 %", label.getText());
            slider.setValue(42.4);
            assertEquals(0.42, pane.getQuality(), 1e-9);
            assertEquals("42 %", label.getText());
        });
    }

    @Test
    void theHelpMenuShowsTheDialogAboutTheApplication() throws Exception {
        final var stage = FxThread.call(() -> {
            final var window = new MainWindow(this.folder);
            final var shown = window.show();
            window.menuItem("About Pixel Matrix…").fire();
            return shown;
        });
        Thread.sleep(300);
        FxThread.run(() -> {
            final var pane = OpenDialog.pane(AboutPane.class);
            final var dialog = (Stage) pane.getScene().getWindow();
            assertSame(stage, dialog.getOwner());
            assertEquals("About Pixel Matrix", dialog.getTitle());
            final var about = new AboutViewModel();
            assertEquals(about.getVersionText(), ((Label) pane.lookup("#versionLabel")).getText());
            assertEquals(Runtime.version().toString(), ((Label) pane.lookup("#javaLabel")).getText());
            assertEquals(about.getSystemText(), ((Label) pane.lookup("#systemLabel")).getText());
            assertTrue(pane.getScene().getStylesheets().stream().anyMatch(sheet -> sheet.endsWith("MainView.css")));
            final var close = (Button) pane.lookupButton(pane.getButtonTypes().getFirst());
            assertEquals("Close", close.getText());
            close.fire();
            assertFalse(dialog.isShowing());
            stage.close();
        });
    }
}
