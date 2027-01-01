package com.apexucl.ui;

import com.apexucl.bl.AppServices;
import javafx.scene.Node;

/**
 * One screen of the console. The shell calls refresh() through this parent type
 * whenever the screen is shown, whatever screen it is (polymorphism in the UI).
 */
abstract class ModuleView {

    private Node root;
    private final MainShell shell;

    protected ModuleView(MainShell shell) {
        this.shell = shell;
    }

    /** The console frame, used to switch screens and refresh the header. */
    protected MainShell shell() {
        return shell;
    }

    final Node getRoot() {
        if (root == null) {
            root = build();
        }
        return root;
    }

    /** Builds the widgets once. */
    protected abstract Node build();

    /** Re-reads the data from the controllers. */
    abstract void refresh();

    /** One-line description under the page title. */
    abstract String subtitle();

    protected AppServices app() {
        return AppServices.get();
    }
}
