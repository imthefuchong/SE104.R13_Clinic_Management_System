package com.example.utils;

import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;

/**
 * Cai dat cap nut chon gioi tinh Nam/Nu dung chung cho cac form:
 * - hai nut thuoc cung mot ToggleGroup, luon co mot nut duoc chon (bam lai nut dang chon khong bo chon);
 * - gan style class "gender-toggle" de nut dang chon duoc to mau, nut con lai bi lam mo (xem style.css).
 */
public final class GenderToggleHelper {
    private GenderToggleHelper() {}

    public static ToggleGroup setup(ToggleButton male, ToggleButton female) {
        ToggleGroup group = new ToggleGroup();
        male.setToggleGroup(group);
        female.setToggleGroup(group);

        for (ToggleButton button : new ToggleButton[]{male, female}) {
            button.getStyleClass().remove("toggle-button-selected");
            if (!button.getStyleClass().contains("gender-toggle")) {
                button.getStyleClass().add("gender-toggle");
            }
        }
        male.getStyleClass().add("gender-male");
        female.getStyleClass().add("gender-female");

        // Khong cho bo chon: bam lai nut dang chon thi giu nguyen lua chon cu.
        group.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                group.selectToggle(oldToggle);
            }
        });
        return group;
    }

    /** "Nam" / "Nữ", hoac null neu chua chon nut nao. */
    public static String getGender(ToggleButton male, ToggleButton female) {
        if (male.isSelected()) {
            return "Nam";
        }
        return female.isSelected() ? "Nữ" : null;
    }

    public static void select(ToggleButton male, ToggleButton female, String gender) {
        if ("Nam".equalsIgnoreCase(gender)) {
            male.setSelected(true);
        } else {
            female.setSelected(true);
        }
    }
}
