package eca.gui.dialogs;

import eca.dataminer.AttributesSelectionService;
import eca.dataminer.AttributesSelectionService.AttributeRankItem;
import eca.gui.ButtonUtils;
import eca.gui.GuiUtils;
import eca.gui.PanelBorderUtils;
import eca.gui.logging.LoggerUtils;
import eca.gui.tables.JDataTableBase;
import eca.text.NumericFormatFactory;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import weka.core.Instances;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.DecimalFormat;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static eca.gui.GuiUtils.showFormattedErrorMessageDialog;

/**
 * Modal dialog for attribute selection based on Information Gain ranking.
 *
 * @author Roman Batygin
 */
@Slf4j
public class AttributeSelectionDialog extends JDialog {

    private static final String TITLE = "Отбор значимых атрибутов (InfoGain)";
    private static final String APPLY_BUTTON_TEXT = "Применить";
    private static final String CANCEL_BUTTON_TEXT = "Отмена";
    private static final String SELECT_POSITIVE_TEXT = "InfoGain > 0";
    private static final String SELECT_ALL_TEXT = "Выбрать все";
    private static final String TABLE_BORDER_TITLE = "Ранжирование признаков";
    private static final String STATUS_LOADING = "Вычисление важности атрибутов...";
    private static final String STATUS_READY_FORMAT = "Оценено атрибутов: %d (выбрано: %d)";
    private static final String EMPTY_SELECTION_WARNING = "Выберите хотя бы один входной атрибут!";

    private static final String NUMBER_COLUMN_NAME = "№";
    private static final String ATTRIBUTE_COLUMN_NAME = "Атрибут";
    private static final String INFO_GAIN_COLUMN_NAME = "InfoGain";
    private static final String[] TABLE_COLUMNS = {
            NUMBER_COLUMN_NAME,
            StringUtils.EMPTY,
            ATTRIBUTE_COLUMN_NAME,
            INFO_GAIN_COLUMN_NAME
    };

    private static final int DIALOG_WIDTH = 520;
    private static final int DIALOG_HEIGHT = 420;
    private static final int LAYOUT_GAP = 5;
    private static final int CONTENT_PADDING = 8;
    private static final int NUMBER_COLUMN_PREFERRED_WIDTH = 50;
    private static final int CHECKBOX_COLUMN_MAX_WIDTH = 25;
    private static final int SCORE_COLUMN_PREFERRED_WIDTH = 120;

    private static final int NUMBER_COLUMN_INDEX = 0;
    private static final int CHECKBOX_COLUMN_INDEX = 1;
    private static final int ATTRIBUTE_COLUMN_INDEX = 2;
    private static final int SCORE_COLUMN_INDEX = 3;

    private static final double DEFAULT_THRESHOLD = 0.0;

    private final Instances data;
    private final AttributesSelectionService selectionService = new AttributesSelectionService();
    private final DecimalFormat decimalFormat;

    private RankTableModel tableModel;
    private JDataTableBase table;
    private JLabel statusLabel;
    private JButton applyButton;
    private JButton selectPositiveButton;
    private JButton selectAllButton;

    private SwingWorker<List<AttributeRankItem>, Void> worker;

    @Getter
    private boolean dialogResult;

    /**
     * Creates a new {@code AttributeSelectionDialog} instance.
     *
     * @param parent                parent frame
     * @param data                  dataset for attribute evaluation
     * @param maximumFractionDigits maximum number of fraction digits for score formatting
     */
    public AttributeSelectionDialog(Frame parent, Instances data, int maximumFractionDigits) {
        super(parent, TITLE, true);
        this.data = data;
        this.decimalFormat = NumericFormatFactory.getInstance();
        this.decimalFormat.setMaximumFractionDigits(maximumFractionDigits);
        initGUI();
        setSize(DIALOG_WIDTH, DIALOG_HEIGHT);
        setLocationRelativeTo(parent);
        startEvaluationWorker();
    }

    private void initGUI() {
        setLayout(new BorderLayout(LAYOUT_GAP, LAYOUT_GAP));
        ((JPanel) getContentPane()).setBorder(
                BorderFactory.createEmptyBorder(CONTENT_PADDING, CONTENT_PADDING, CONTENT_PADDING, CONTENT_PADDING));

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cancelDialog();
            }
        });

        // Top panel with quick selection buttons
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, LAYOUT_GAP, 0));
        selectPositiveButton = ButtonUtils.createButton(SELECT_POSITIVE_TEXT);
        selectAllButton = ButtonUtils.createButton(SELECT_ALL_TEXT);
        selectPositiveButton.setEnabled(false);
        selectAllButton.setEnabled(false);

        selectPositiveButton.addActionListener(e -> {
            tableModel.selectByThreshold(DEFAULT_THRESHOLD);
            updateStatus();
        });
        selectAllButton.addActionListener(e -> {
            tableModel.selectAll();
            updateStatus();
        });

        topPanel.add(selectPositiveButton);
        topPanel.add(selectAllButton);
        add(topPanel, BorderLayout.NORTH);

        // Center table
        tableModel = new RankTableModel(Collections.emptyList());
        tableModel.addTableModelListener(e -> updateStatus());
        table = new JDataTableBase(tableModel);
        table.getColumnModel().getColumn(NUMBER_COLUMN_INDEX).setPreferredWidth(NUMBER_COLUMN_PREFERRED_WIDTH);
        table.getColumnModel().getColumn(NUMBER_COLUMN_INDEX).setMaxWidth(NUMBER_COLUMN_PREFERRED_WIDTH);
        table.getColumnModel().getColumn(NUMBER_COLUMN_INDEX).setMinWidth(NUMBER_COLUMN_PREFERRED_WIDTH);
        table.getColumnModel().getColumn(CHECKBOX_COLUMN_INDEX).setMaxWidth(CHECKBOX_COLUMN_MAX_WIDTH);
        table.getColumnModel().getColumn(SCORE_COLUMN_INDEX).setPreferredWidth(SCORE_COLUMN_PREFERRED_WIDTH);
        table.setAutoResizeOff(false);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(PanelBorderUtils.createTitledBorder(TABLE_BORDER_TITLE));
        add(scrollPane, BorderLayout.CENTER);

        // Bottom panel with status and action buttons
        JPanel bottomPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel(STATUS_LOADING);
        bottomPanel.add(statusLabel, BorderLayout.WEST);

        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, LAYOUT_GAP, 0));
        applyButton = ButtonUtils.createButton(APPLY_BUTTON_TEXT);
        applyButton.setEnabled(false);
        JButton cancelButton = ButtonUtils.createButton(CANCEL_BUTTON_TEXT);

        applyButton.addActionListener(e -> {
            if (getSelectedAttributeNames().isEmpty()) {
                JOptionPane.showMessageDialog(this, EMPTY_SELECTION_WARNING, null, JOptionPane.WARNING_MESSAGE);
                return;
            }
            dialogResult = true;
            setVisible(false);
        });

        cancelButton.addActionListener(e -> cancelDialog());

        buttonsPanel.add(applyButton);
        buttonsPanel.add(cancelButton);
        bottomPanel.add(buttonsPanel, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void startEvaluationWorker() {
        worker = new SwingWorker<>() {
            @Override
            protected List<AttributeRankItem> doInBackground() throws Exception {
                return selectionService.evaluateInfoGain(data);
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                try {
                    List<AttributeRankItem> items = get();
                    tableModel.setItems(items);
                    applyButton.setEnabled(true);
                    selectPositiveButton.setEnabled(true);
                    selectAllButton.setEnabled(true);
                    updateStatus();
                } catch (Exception ex) {
                    LoggerUtils.error(log, ex);
                    showFormattedErrorMessageDialog(AttributeSelectionDialog.this, ex.getMessage());
                    dispose();
                }
            }
        };
        worker.execute();
    }

    @Override
    public void dispose() {
        cancelWorker();
        worker = null;
        if (tableModel != null) {
            tableModel.clear();
            tableModel = null;
        }
        table = null;
        GuiUtils.removeComponents(this);
        super.dispose();
    }

    private void cancelDialog() {
        cancelWorker();
        dialogResult = false;
        setVisible(false);
    }

    private void cancelWorker() {
        if (worker != null && !worker.isDone()) {
            worker.cancel(true);
        }
    }

    private void updateStatus() {
        long selectedCount = tableModel.getItems().stream().filter(AttributeRankItem::isSelected).count();
        statusLabel.setText(String.format(STATUS_READY_FORMAT, tableModel.getRowCount(), selectedCount));
    }

    /**
     * Returns the set of attribute names selected by the user.
     *
     * @return set of selected attribute names
     */
    public Set<String> getSelectedAttributeNames() {
        return tableModel.getItems().stream()
                .filter(AttributeRankItem::isSelected)
                .map(AttributeRankItem::getName)
                .collect(Collectors.toSet());
    }

    private class RankTableModel extends AbstractTableModel {

        @Getter
        private List<AttributeRankItem> items;

        RankTableModel(List<AttributeRankItem> items) {
            this.items = items;
        }

        void setItems(List<AttributeRankItem> items) {
            this.items = items;
            fireTableDataChanged();
        }

        void selectByThreshold(double threshold) {
            items.forEach(item -> item.setSelected(item.getInfoGain() > threshold));
            fireTableDataChanged();
        }

        void selectAll() {
            items.forEach(item -> item.setSelected(true));
            fireTableDataChanged();
        }

        void clear() {
            items.clear();
        }

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return TABLE_COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return TABLE_COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return switch (columnIndex) {
                case NUMBER_COLUMN_INDEX -> Integer.class;
                case CHECKBOX_COLUMN_INDEX -> Boolean.class;
                default -> String.class;
            };
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return columnIndex == CHECKBOX_COLUMN_INDEX;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            AttributeRankItem item = items.get(rowIndex);
            return switch (columnIndex) {
                case NUMBER_COLUMN_INDEX -> rowIndex + 1;
                case CHECKBOX_COLUMN_INDEX -> item.isSelected();
                case ATTRIBUTE_COLUMN_INDEX -> item.getName();
                case SCORE_COLUMN_INDEX -> decimalFormat.format(item.getInfoGain());
                default -> null;
            };
        }

        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            if (columnIndex == CHECKBOX_COLUMN_INDEX && aValue instanceof Boolean selected) {
                items.get(rowIndex).setSelected(selected);
                fireTableCellUpdated(rowIndex, columnIndex);
            }
        }
    }
}