package org.flexitech.framework.products.fx_mysql_workbench.ui;

import java.io.IOException;
import java.io.InputStream;

import io.github.itech_framework.java_fx.utils.SVGUtil;
import javafx.animation.PauseTransition;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Bounds;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

public class SvgIcon extends StackPane {
    private final SVGPath svgPath = new SVGPath();
    private final DoubleProperty iconSize = new SimpleDoubleProperty(24);
    private final StringProperty svgFilePath = new SimpleStringProperty();
    private Scale scaleTransform = new Scale();

    public SvgIcon() {
        initialize();
    }

    private void initialize() {
        svgPath.getStyleClass().add("svg-icon-path");
        
        // Apply the scale transform to the svgPath
        svgPath.getTransforms().add(scaleTransform);
        
        getChildren().add(svgPath);

        // Size bindings - bind to the StackPane, not the SVG directly
        prefWidthProperty().bind(iconSize);
        prefHeightProperty().bind(iconSize);
        maxWidthProperty().bind(iconSize);
        minWidthProperty().bind(iconSize);
        maxHeightProperty().bind(iconSize);
        minHeightProperty().bind(iconSize);

        // Update when file path changes
        svgFilePath.addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.isEmpty()) {
                loadSvgFile(newVal);
            }
        });
        
        // Update scale when icon size changes
        iconSize.addListener((obs, oldSize, newSize) -> {
            if (svgPath.getContent() != null && !svgPath.getContent().isEmpty()) {
                scaleSvg();
            }
        });
    }

    public void setIconSize(double size) {
        iconSize.set(size);
    }

    public double getIconSize() {
        return iconSize.get();
    }

    public DoubleProperty iconSizeProperty() {
        return iconSize;
    }

    public void setSvgFile(String path) {
        svgFilePath.set(path);
    }

    public String getSvgFile() {
        return svgFilePath.get();
    }

    public StringProperty svgFileProperty() {
        return svgFilePath;
    }
    
    public void setColor(Color color) {
        svgPath.setFill(Color.TRANSPARENT);
        svgPath.setStroke(color);
    }
    
    public void setStrokeWidth(double width) {
        svgPath.setStrokeWidth(width);
    }

    private void loadSvgFile(String path) {
        try (InputStream svgStream = getClass().getResourceAsStream(path)) {
            if (svgStream == null) {
                throw new IOException("SVG resource not found: " + path);
            }
            String pathData = SVGUtil.extractPathData(svgStream);
            svgPath.setContent(pathData);
            scaleSvg();
        } catch (Exception e) {
            System.err.println("Error loading SVG: " + path);
            e.printStackTrace();
        }
    }

    private void scaleSvg() {
        Bounds bounds = svgPath.getBoundsInLocal();
        if (bounds.getWidth() == 0 || bounds.getHeight() == 0) {
            // Try again after a short delay if bounds are not ready
            PauseTransition pause = new PauseTransition(Duration.millis(10));
            pause.setOnFinished(event -> {
                Bounds retryBounds = svgPath.getBoundsInLocal();
                if (retryBounds.getWidth() > 0 && retryBounds.getHeight() > 0) {
                    applyScale(retryBounds);
                }
            });
            pause.play();
            return;
        }
        applyScale(bounds);
    }
    
    private void applyScale(Bounds bounds) {
        double scale = Math.min(
                iconSize.get() / bounds.getWidth(),
                iconSize.get() / bounds.getHeight()
        );
        
        // Center the scaled content
        double centerX = bounds.getMinX() + bounds.getWidth() / 2;
        double centerY = bounds.getMinY() + bounds.getHeight() / 2;
        
        scaleTransform.setPivotX(centerX);
        scaleTransform.setPivotY(centerY);
        scaleTransform.setX(scale);
        scaleTransform.setY(scale);
        
        // Optional: Adjust stroke width for better visibility at small sizes
        if (iconSize.get() < 16) {
            svgPath.setStrokeWidth(1.0);
        } else if (iconSize.get() < 24) {
            svgPath.setStrokeWidth(1.5);
        } else {
            svgPath.setStrokeWidth(2.0);
        }
    }
}