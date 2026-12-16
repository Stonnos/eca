package eca.gui.frames;

import com.sun.management.OperatingSystemMXBean;
import eca.gui.PanelBorderUtils;
import jiconfont.icons.font_awesome.FontAwesome;
import jiconfont.swing.IconFontSwing;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;

import static eca.gui.ButtonUtils.createButton;
import static eca.gui.GuiUtils.ICON_SIZE;

/**
 * System resources (CPU and Memory) monitoring frame.
 *
 * @author Roman Batygin
 */
public class SystemMonitorFrame extends JFrame {

    private static final String TITLE = "Мониторинг ресурсов";
    private static final String CPU_PANEL_TITLE_FORMAT = "Процессор (CPU, ядер: %d)";
    private static final String PROCESS_CPU_LABEL = "Процесс:";
    private static final String SYSTEM_CPU_LABEL = "Система:";
    private static final String MEMORY_PANEL_TITLE = "Память и потоки JVM";
    private static final String HEAP_MEMORY_LABEL = "Heap память:";
    private static final String NON_HEAP_MEMORY_LABEL = "Non-Heap:";
    private static final String ACTIVE_THREADS_LABEL = "Активные потоки:";
    private static final String GC_BUTTON_TEXT = "Очистить память (GC)";
    private static final String CALCULATING_TEXT = "Вычисление...";

    private static final String HEAP_MEMORY_FORMAT = "%d / %d MB (%.0f%%)";
    private static final String NON_HEAP_MEMORY_FORMAT = "%d MB";
    private static final String PERCENT_FORMAT = "%d%%";

    private static final int DEFAULT_WIDTH = 420;
    private static final int DEFAULT_HEIGHT = 270;
    private static final int UPDATE_INTERVAL_MS = 2000;
    private static final int BYTES_IN_MB = 1024 * 1024;
    private static final int PERCENT_MULTIPLIER = 100;
    private static final double WARNING_THRESHOLD = 0.75;
    private static final double CRITICAL_THRESHOLD = 0.85;

    private static final Color WARNING_COLOR = new Color(240, 173, 78);
    private static final Color CRITICAL_COLOR = new Color(217, 83, 79);

    private final OperatingSystemMXBean osBean;
    private final MemoryMXBean memoryBean;
    private final ThreadMXBean threadBean;

    private final JProgressBar processCpuBar = new JProgressBar(0, PERCENT_MULTIPLIER);
    private final JProgressBar systemCpuBar = new JProgressBar(0, PERCENT_MULTIPLIER);
    private final JProgressBar heapMemoryBar = new JProgressBar();
    private final JLabel nonHeapLabel = new JLabel();
    private final JLabel threadsLabel = new JLabel();

    private final Timer updateTimer;

    public SystemMonitorFrame(JFrame parent) {
        this.osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        this.memoryBean = ManagementFactory.getMemoryMXBean();
        this.threadBean = ManagementFactory.getThreadMXBean();

        this.setTitle(TITLE);
        this.setIconImage(parent.getIconImage());
        this.setSize(DEFAULT_WIDTH, DEFAULT_HEIGHT);
        this.setResizable(false);
        this.setDefaultCloseOperation(HIDE_ON_CLOSE);

        this.createGUI();
        this.updateTimer = new Timer(UPDATE_INTERVAL_MS, e -> updateMetrics());
        this.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                updateTimer.stop();
            }
        });
        this.setLocationRelativeTo(parent);
    }

    private void createGUI() {
        JPanel mainPanel = new JPanel(new GridBagLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // CPU Panel
        JPanel cpuPanel = new JPanel(new GridBagLayout());
        int availableProcessors = Runtime.getRuntime().availableProcessors();
        cpuPanel.setBorder(PanelBorderUtils.createTitledBorder(
                String.format(CPU_PANEL_TITLE_FORMAT, availableProcessors)));
        processCpuBar.setStringPainted(true);
        systemCpuBar.setStringPainted(true);

        cpuPanel.add(new JLabel(PROCESS_CPU_LABEL), new GridBagConstraints(0, 0, 1, 1, 0, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 5, 4, 10), 0, 0));
        cpuPanel.add(processCpuBar, new GridBagConstraints(1, 0, 1, 1, 1, 0,
                GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(4, 0, 4, 5), 0, 0));

        cpuPanel.add(new JLabel(SYSTEM_CPU_LABEL), new GridBagConstraints(0, 1, 1, 1, 0, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 5, 4, 10), 0, 0));
        cpuPanel.add(systemCpuBar, new GridBagConstraints(1, 1, 1, 1, 1, 0,
                GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(4, 0, 4, 5), 0, 0));

        // Memory & Threads Panel
        JPanel memoryPanel = new JPanel(new GridBagLayout());
        memoryPanel.setBorder(PanelBorderUtils.createTitledBorder(MEMORY_PANEL_TITLE));
        heapMemoryBar.setStringPainted(true);

        memoryPanel.add(new JLabel(HEAP_MEMORY_LABEL), new GridBagConstraints(0, 0, 1, 1, 0, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 5, 4, 10), 0, 0));
        memoryPanel.add(heapMemoryBar, new GridBagConstraints(1, 0, 1, 1, 1, 0,
                GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(4, 0, 4, 5), 0, 0));

        memoryPanel.add(new JLabel(NON_HEAP_MEMORY_LABEL), new GridBagConstraints(0, 1, 1, 1, 0, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 5, 4, 10), 0, 0));
        memoryPanel.add(nonHeapLabel, new GridBagConstraints(1, 1, 1, 1, 1, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 0, 4, 5), 0, 0));

        memoryPanel.add(new JLabel(ACTIVE_THREADS_LABEL), new GridBagConstraints(0, 2, 1, 1, 0, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 5, 4, 10), 0, 0));
        memoryPanel.add(threadsLabel, new GridBagConstraints(1, 2, 1, 1, 1, 0,
                GridBagConstraints.WEST, GridBagConstraints.NONE, new Insets(4, 0, 4, 5), 0, 0));

        // GC Button
        JButton gcButton = createButton(GC_BUTTON_TEXT);
        gcButton.setIcon(IconFontSwing.buildIcon(FontAwesome.TRASH_O, ICON_SIZE));
        gcButton.addActionListener(e -> {
            System.gc();
            updateMetrics();
        });

        mainPanel.add(cpuPanel, new GridBagConstraints(0, 0, 1, 1, 1, 0,
                GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 8, 0), 0, 0));
        mainPanel.add(memoryPanel, new GridBagConstraints(0, 1, 1, 1, 1, 0,
                GridBagConstraints.CENTER, GridBagConstraints.BOTH, new Insets(0, 0, 10, 0), 0, 0));
        mainPanel.add(gcButton, new GridBagConstraints(0, 2, 1, 1, 1, 0,
                GridBagConstraints.EAST, GridBagConstraints.NONE, new Insets(0, 0, 0, 0), 0, 0));

        this.add(mainPanel);
    }

    @Override
    public void setVisible(boolean visible) {
        if (visible) {
            updateMetrics();
            updateTimer.start();
        } else {
            updateTimer.stop();
        }
        super.setVisible(visible);
    }

    @Override
    public void dispose() {
        updateTimer.stop();
        super.dispose();
    }

    private void updateMetrics() {
        // CPU
        updateCpuBar(processCpuBar, osBean.getProcessCpuLoad(), true);
        updateCpuBar(systemCpuBar, osBean.getCpuLoad(), false);

        // Heap memory
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        long usedHeapMb = heapUsage.getUsed() / BYTES_IN_MB;
        long maxHeapMb = heapUsage.getMax() / BYTES_IN_MB;
        double ratio = maxHeapMb > 0 ? (double) usedHeapMb / maxHeapMb : 0;

        heapMemoryBar.setMaximum((int) maxHeapMb);
        heapMemoryBar.setValue((int) usedHeapMb);
        heapMemoryBar.setString(String.format(HEAP_MEMORY_FORMAT, usedHeapMb, maxHeapMb, ratio * PERCENT_MULTIPLIER));
        updateProgressBarColor(heapMemoryBar, ratio);

        // Non-Heap & Threads
        long usedNonHeapMb = memoryBean.getNonHeapMemoryUsage().getUsed() / BYTES_IN_MB;
        nonHeapLabel.setText(String.format(NON_HEAP_MEMORY_FORMAT, usedNonHeapMb));
        threadsLabel.setText(String.valueOf(threadBean.getThreadCount()));
    }

    private void updateCpuBar(JProgressBar bar, double load, boolean applyColorCoding) {
        if (load >= 0) {
            int percent = (int) Math.round(load * PERCENT_MULTIPLIER);
            bar.setValue(percent);
            bar.setString(String.format(PERCENT_FORMAT, percent));
            if (applyColorCoding) {
                updateProgressBarColor(bar, load);
            }
        } else {
            bar.setValue(0);
            bar.setString(CALCULATING_TEXT);
            if (applyColorCoding) {
                bar.setForeground(UIManager.getColor("ProgressBar.foreground"));
            }
        }
    }

    private void updateProgressBarColor(JProgressBar bar, double ratio) {
        if (ratio >= CRITICAL_THRESHOLD) {
            bar.setForeground(CRITICAL_COLOR);
        } else if (ratio >= WARNING_THRESHOLD) {
            bar.setForeground(WARNING_COLOR);
        } else {
            bar.setForeground(UIManager.getColor("ProgressBar.foreground"));
        }
    }
}