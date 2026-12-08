package net.hyper.desktop;

import javax.swing.*;
import java.awt.*;

public class SettingsDialog extends JDialog {

    private final LaunchConfigService configService;
    private final LaunchConfigService.ConfigData data;

    private final JSpinner minRamSpinner;
    private final JSpinner maxRamSpinner;
    private final JTextField widthField;
    private final JTextField heightField;
    private final JCheckBox fullscreenCheck;
    private final JCheckBox g1gcCheck;
    private final JTextField extraArgsField;
    private final JComboBox<String> fsrCombo;

    public SettingsDialog(Frame owner, LaunchConfigService configService) {
        super(owner, "Configuracion - RAM, Resolucion y Optimizacion", true);
        this.configService = configService;
        this.data = configService.load();

        setLayout(new BorderLayout(8, 8));

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));

        minRamSpinner = new JSpinner(new SpinnerNumberModel(data.minRamMb, 512, 65536, 256));
        maxRamSpinner = new JSpinner(new SpinnerNumberModel(data.maxRamMb, 1024, 65536, 512));
        widthField = new JTextField(String.valueOf(data.width), 8);
        heightField = new JTextField(String.valueOf(data.height), 8);
        fullscreenCheck = new JCheckBox("Iniciar a pantalla completa", data.fullscreen);
        g1gcCheck = new JCheckBox("Activar optimizacion G1GC (JVM)", data.g1gcOptimization);
        extraArgsField = new JTextField(data.extraJvmArgs, 20);
        fsrCombo = new JComboBox<>(new String[]{"NONE", "FSR_1", "FSR_2", "FSR_3"});
        fsrCombo.setSelectedItem(data.fsrMode != null ? data.fsrMode : "NONE");

        form.add(new JLabel("RAM minima (MB):"));
        form.add(minRamSpinner);

        form.add(new JLabel("RAM maxima (MB):"));
        form.add(maxRamSpinner);

        form.add(new JLabel("Ancho de ventana (px):"));
        form.add(widthField);

        form.add(new JLabel("Alto de ventana (px):"));
        form.add(heightField);

        form.add(new JLabel("Pantalla:"));
        form.add(fullscreenCheck);

        form.add(new JLabel("Optimizacion:"));
        form.add(g1gcCheck);

        form.add(new JLabel("Argumentos JVM extra:"));
        form.add(extraArgsField);
        form.add(new JLabel("Escalado AMD FSR:"));
        form.add(fsrCombo);

        add(form, BorderLayout.CENTER);

        JTextArea ramNoteArea = new JTextArea(
            "Recomendado: 4 a 6 GB de RAM (4096 - 6144 MB). " +
            "Asignar 8 GB, 16 GB o mas puede causar pausas mayores y mas tirones."
        );
        ramNoteArea.setEditable(false);
        ramNoteArea.setLineWrap(true);
        ramNoteArea.setWrapStyleWord(true);
        ramNoteArea.setOpaque(false);
        ramNoteArea.setFont(ramNoteArea.getFont().deriveFont(Font.ITALIC, 11f));
        ramNoteArea.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        add(ramNoteArea, BorderLayout.NORTH);


        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveBtn = new JButton("Guardar");
        JButton cancelBtn = new JButton("Cancelar");

        saveBtn.addActionListener(e -> onSave());
        cancelBtn.addActionListener(e -> dispose());

        buttons.add(cancelBtn);
        buttons.add(saveBtn);
        add(buttons, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(owner);
    }

    private void onSave() {
        int minMb = (Integer) minRamSpinner.getValue();
        int maxMb = (Integer) maxRamSpinner.getValue();
        if (minMb > maxMb) {
            JOptionPane.showMessageDialog(
                this,
                "La RAM minima no puede ser mayor que la RAM maxima.",
                "Rango invalido",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {
            data.minRamMb = minMb;
            data.maxRamMb = maxMb;
            data.width = Integer.parseInt(widthField.getText().trim());
            data.height = Integer.parseInt(heightField.getText().trim());
            data.fullscreen = fullscreenCheck.isSelected();
            data.g1gcOptimization = g1gcCheck.isSelected();
            data.extraJvmArgs = extraArgsField.getText().trim();
            Object selectedFsr = fsrCombo.getSelectedItem();
            data.fsrMode = selectedFsr != null ? selectedFsr.toString() : "NONE";

            configService.save(data);
            dispose();
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                this,
                "El ancho y alto deben ser numeros enteros.",
                "Valor invalido",
                JOptionPane.WARNING_MESSAGE
            );
        }
    }
}
