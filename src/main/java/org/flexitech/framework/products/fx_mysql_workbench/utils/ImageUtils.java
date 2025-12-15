package org.flexitech.framework.products.fx_mysql_workbench.utils;

import org.flexitech.framework.products.fx_mysql_workbench.ui.SvgIcon;

import io.github.itech_framework.core.utils.validator.CommonValidator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;

public class ImageUtils {

	public static ImageView createImageView(String resourcePath) {
		Image image = new Image(ImageUtils.class.getResourceAsStream(resourcePath), 14, 14, true, true);
		ImageView imageView = new ImageView(image);
		imageView.setSmooth(true);
		imageView.setCache(true);
		return imageView;
	}

	public static SvgIcon createSvgIconView(String svgIconPath, Color color) {
		SvgIcon svgIcon = new SvgIcon();
		svgIcon.setIconSize(14);
		svgIcon.setSvgFile(svgIconPath);
		if (color != null)
			svgIcon.setColor(color);
		return svgIcon;
	}
}
