/*
 *   Copyright (c) 2016.  Jefferson Lab (JLab). All rights reserved. Permission
 *   to use, copy, modify, and distribute  this software and its documentation for
 *   educational, research, and not-for-profit purposes, without fee and without a
 *   signed licensing agreement.
 *
 *   IN NO EVENT SHALL JLAB BE LIABLE TO ANY PARTY FOR DIRECT, INDIRECT, SPECIAL
 *   INCIDENTAL, OR CONSEQUENTIAL DAMAGES, INCLUDING LOST PROFITS, ARISING
 *   OUT OF THE USE OF THIS SOFTWARE AND ITS DOCUMENTATION, EVEN IF JLAB HAS
 *   BEEN ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 *
 *   JLAB SPECIFICALLY DISCLAIMS ANY WARRANTIES, INCLUDING, BUT NOT LIMITED TO,
 *   THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 *   PURPOSE. THE CLARA SOFTWARE AND ACCOMPANYING DOCUMENTATION, IF ANY,
 *   PROVIDED HEREUNDER IS PROVIDED "AS IS". JLAB HAS NO OBLIGATION TO PROVIDE
 *   MAINTENANCE, SUPPORT, UPDATES, ENHANCEMENTS, OR MODIFICATIONS.
 *
 *   This software was developed under the United States Government license.
 *   For more information contact author at gurjyan@jlab.org
 *   Department of Experimental Nuclear Physics, Jefferson Lab.
 */

package org.jlab.coda.cedit.forms.simple;

import org.jlab.coda.cedit.cooldesktop.DrawingCanvas;
import org.jlab.coda.cedit.system.JCGComponent;
import org.jlab.coda.cedit.system.JCGErsapLink;
import org.jlab.coda.cedit.system.JCGOutputPort;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Specialized link form for EJFAT to ERSAP connections.
 * Manages ERSAP-specific properties like service name and stream count.
 */
public class EjfatToErsapLinkForm extends JFrame {

    private final JCGErsapLink link;
    private final DrawingCanvas canvas;

    // UI Components
    private JTextField sourceTextField;
    private JTextField destinationTextField;
    private JComboBox<String> outputPortComboBox;
    private JTextField ersapServiceNameTextField;
    private JSpinner streamCountSpinner;
    private JButton okButton;
    private JButton cancelButton;
    private JButton removeButton;

    public EjfatToErsapLinkForm(DrawingCanvas canvas, JCGErsapLink link, boolean editable) {
        this.canvas = canvas;
        this.link = link;

        initComponents();
        populateForm();

        if (!editable) {
            outputPortComboBox.setEnabled(false);
            ersapServiceNameTextField.setEnabled(false);
            streamCountSpinner.setEnabled(false);
            okButton.setEnabled(false);
            removeButton.setEnabled(false);
        }
    }

    private void initComponents() {
        setTitle("EJFAT to ERSAP Link");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        // General panel
        JPanel generalPanel = new JPanel(new GridBagLayout());
        generalPanel.setBorder(new TitledBorder("General"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0; gbc.gridy = 0;
        generalPanel.add(new JLabel("Source:"), gbc);
        gbc.gridx = 1;
        sourceTextField = new JTextField(20);
        sourceTextField.setEditable(false);
        generalPanel.add(sourceTextField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        generalPanel.add(new JLabel("Destination:"), gbc);
        gbc.gridx = 1;
        destinationTextField = new JTextField(20);
        destinationTextField.setEditable(false);
        generalPanel.add(destinationTextField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        generalPanel.add(new JLabel("Output Port:"), gbc);
        gbc.gridx = 1;
        outputPortComboBox = new JComboBox<>(new String[]{"OUT1", "OUT2", "OUT3", "OUT4"});
        generalPanel.add(outputPortComboBox, gbc);

        // ERSAP panel
        JPanel ersapPanel = new JPanel(new GridBagLayout());
        ersapPanel.setBorder(new TitledBorder("ERSAP Configuration"));
        gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0; gbc.gridy = 0;
        ersapPanel.add(new JLabel("Service Name:"), gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        ersapServiceNameTextField = new JTextField(30);
        ersapServiceNameTextField.setToolTipText("Name of the ERSAP service to process data");
        ersapPanel.add(ersapServiceNameTextField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        ersapPanel.add(new JLabel("Stream Count:"), gbc);
        gbc.gridx = 1;
        streamCountSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 64, 1));
        streamCountSpinner.setToolTipText("Number of parallel processing streams");
        ersapPanel.add(streamCountSpinner, gbc);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        okButton = new JButton(new OkAction());
        cancelButton = new JButton(new CancelAction());
        removeButton = new JButton(new RemoveAction());
        buttonPanel.add(okButton);
        buttonPanel.add(removeButton);
        buttonPanel.add(cancelButton);

        // Main layout
        Container contentPane = getContentPane();
        contentPane.setLayout(new BorderLayout(10, 10));

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        mainPanel.add(generalPanel);
        mainPanel.add(Box.createVerticalStrut(10));
        mainPanel.add(ersapPanel);

        contentPane.add(mainPanel, BorderLayout.CENTER);
        contentPane.add(buttonPanel, BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);
    }

    private void populateForm() {
        sourceTextField.setText(link.getSourceComponentName());
        destinationTextField.setText(link.getDestinationComponentName());

        // Set output port from link
        String port = link.getSourceOutputPort();
        if (port != null && !port.isEmpty()) {
            outputPortComboBox.setSelectedItem(port);
        } else {
            outputPortComboBox.setSelectedItem("OUT1");
        }

        ersapServiceNameTextField.setText(link.getErsapServiceName());
        streamCountSpinner.setValue(link.getStreamCount());
    }

    private class OkAction extends AbstractAction {
        OkAction() {
            putValue(NAME, "Ok");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            // Save output port to link
            String selectedPort = (String) outputPortComboBox.getSelectedItem();
            link.setSourceOutputPort(selectedPort);

            // Save ERSAP-specific properties
            link.setErsapServiceName(ersapServiceNameTextField.getText().trim());
            link.setStreamCount((Integer) streamCountSpinner.getValue());

            // Update link name with port number
            JCGOutputPort port = JCGOutputPort.fromString(selectedPort);
            if (port != null) {
                String newName = link.getSourceComponentName() + "-" + port.getPortNumber() +
                                "_" + link.getDestinationComponentName();
                link.setName(newName);
            }

            // Add links to both components
            JCGComponent sourceComp = canvas.getGCMPs().get(link.getSourceComponentName());
            JCGComponent destComp = canvas.getGCMPs().get(link.getDestinationComponentName());

            if (sourceComp != null) {
                sourceComp.addLnk(link);
            }
            if (destComp != null) {
                destComp.addLnk(link);
            }

            canvas.repaint();
            dispose();
        }
    }

    private class CancelAction extends AbstractAction {
        CancelAction() {
            putValue(NAME, "Cancel");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            dispose();
        }
    }

    private class RemoveAction extends AbstractAction {
        RemoveAction() {
            putValue(NAME, "Remove");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            JCGComponent sourceComp = canvas.getGCMPs().get(link.getSourceComponentName());
            JCGComponent destComp = canvas.getGCMPs().get(link.getDestinationComponentName());

            if (sourceComp != null) {
                sourceComp.removeLnk(link);
            }
            if (destComp != null) {
                destComp.removeLnk(link);
            }

            canvas.repaint();
            dispose();
        }
    }
}
