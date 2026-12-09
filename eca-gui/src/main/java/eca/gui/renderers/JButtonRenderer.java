package eca.gui.renderers;

import eca.gui.GuiUtils;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

import javax.swing.*;
import javax.swing.table.TableCellRenderer;
import java.awt.*;

/**
 * @author Roman Batygin
 */

public class JButtonRenderer extends JButton implements TableCellRenderer {

    private final String text;

    @Setter
    @Getter
    private String tooltip;

    public JButtonRenderer(String text) {
        this.text = text;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value,
                                                   boolean isSelected, boolean hasFocus, int row, int column) {
        GuiUtils.updateForegroundAndBackGround(this, table, isSelected);
        this.setFont(new Font(table.getFont().getName(), Font.BOLD,
                table.getFont().getSize()));
        this.setText(text);
        if (StringUtils.isNotEmpty(tooltip)) {
            this.setToolTipText(tooltip);
        }
        return this;
    }

}
