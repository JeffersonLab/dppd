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

package org.jlab.coda.cedit.cooldesktop;


import org.jlab.coda.cedit.forms.simple.SComponentForm;
import org.jlab.coda.cedit.forms.simple.SNLinkForm;
import org.jlab.coda.cedit.forms.simple.SOutputForm;
import org.jlab.coda.cedit.forms.simple.FpgaToEjfatLinkForm;
import org.jlab.coda.cedit.forms.simple.EjfatToErsapLinkForm;
import org.jlab.coda.cedit.system.*;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.geom.Rectangle2D;
import java.awt.geom.AffineTransform;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.AffineTransformOp;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.io.IOException;

/**
 * Interactive drawing surface for the visual DAQ configuration editor.
 * Renders CODA components as draggable icons and allows users to create data flow
 * links between them by click-and-drag operations.
 *
 * <p>Key features:
 * <ul>
 *   <li>Component placement with snap-to-grid option</li>
 *   <li>Link creation with validation (enforces allowed component type connections)</li>
 *   <li>Zoom in/out with coordinate transformation</li>
 *   <li>Group selection mode for bulk operations on same-type components</li>
 *   <li>Double-click opens component configuration dialogs</li>
 * </ul>
 *
 * <p>The canvas maintains a static map of all components (GCMPs) shared across
 * the application, enabling other UI components to access the current configuration.
 */
public class DrawingCanvas extends JPanel {


    private final double GRIDSIZE = 40.0;
    private final double FONTSIZE = 16.0;
    private double gridSize = GRIDSIZE;
    private double x, y, w, h, _x, _y;
    private int prevX, prevY;
    private double px, py;

    private int x1;
    private int y1;

    // needed for dragging a component with a link (to draw end point of the link)
    private int xEndDrag;
    private int yEndDrag;

    private Rectangle2D rectangle;

    private Cursor curCursor;

    private Graphics2D g2D;

    private BufferedImage bufferedImage;

    private static ConcurrentHashMap<String, JCGComponent> GCMPs = new ConcurrentHashMap<>();

    private JCGComponent supervisor = new JCGComponent();

    private Map<String, JCoordinate> _unZoomGCMPs = new HashMap<String, JCoordinate>();

    private String selectedGCmpName = "undefined";
    public Set<JCGComponent> selectedGroup = new HashSet<>();
    private String selectedGroupType = "undefined";

    private boolean isMovable = true;
    private boolean isAllowed2Move = true;

    private boolean isActiveGrid = false;
    private boolean isGridVisible = false;

    // Group mode: enables multi-select of same-type components for bulk operations.
    // Click first component to set the group type, then click others of same type to add.
    public boolean isGroupMode = false;

    private double zmv = 1.0;
    private AffineTransformOp affineTransportOp;
    private double fontSize = FONTSIZE;
    private Font font;

    // Link mode: click-and-drag from source component to destination to create a data link.
    // Valid connections are enforced by isLinkAllowed() based on component types.
    private boolean isLinkMode = false;
    private boolean isBoxesOn = true;
    private double lineStartX, lineStartY, lineEndX, lineEndY;
    private String lineStartGc = "undefined", lineEndGc = "undefined";
    private String lineStartGcType = "undefined", lineEndGcType = "undefined";
    private boolean isLineStartGcStreaming = false, isLineEndGcStreaming = false;
    private JCGOutputPort selectedOutputPort = JCGOutputPort.OUT1;  // Track which output port was clicked

    private ArrayList<String> sourceNetworkInfo = new ArrayList<String>();
    private ArrayList<String> destinationNetworkInfo = new ArrayList<String>();

    private DrawingCanvas me;

    private boolean isMousePressed = false;
    private boolean isEditable = true;

    public int rocIndex = 0;
    public int dcIndex = 0;
    public int sebIndex = 0;
    public int pebIndex = 0;
    public int erIndex = 0;
    public int slcIndex = 0;
    public int fcsIndex = 0;
    public int usrIndex = 0;
    public int fileIndex = 0;

    public DrawingCanvas(double w, double h) {
        this.w = w;
        this.h = h;
        setBackground(Color.white);
        setPreferredSize(new Dimension(3300, 3300));
        addMouseListener(new MyMouseListener());
        addMouseMotionListener(new MyMouseMotionListener());
        font = new Font("Serif", Font.PLAIN, (int) fontSize);
        zoomImage();
        me = this;

    }

    public DrawingCanvas(double w, double h, boolean isEditable) {
        this.w = w;
        this.h = h;
        this.isEditable = isEditable;
        setBackground(Color.white);
        setPreferredSize(new Dimension(3300, 3300));
        addMouseListener(new MyMouseListener());
        addMouseMotionListener(new MyMouseMotionListener());
        font = new Font("Serif", Font.PLAIN, (int) fontSize);
        zoomImage();
        me = this;

    }


    public JCGComponent getSupervisor() {
        return supervisor;
    }

    public void setSupervisor(JCGComponent supervisor) {
        this.supervisor = supervisor;
    }


    public static JCGComponent getComp(String name) {
        return GCMPs.get(name);
    }

    public void refresh() {
        drawGrid(gridSize);

        if (isGroupMode) {
            for (JCGComponent gc : GCMPs.values()) {
                if (gc.getName().equals(selectedGCmpName)) {
                    if (selectedGroup.isEmpty()) {
                        g2D.setColor(Color.RED);
                    } else {
                        if (gc.getType().equals(selectedGroupType)) {
                            g2D.setColor(Color.RED);
                        } else {
                            g2D.setColor(Color.BLACK);
                        }
                    }
                } else {
                    if (selectedGroup.contains(gc)) {
                        g2D.setColor(Color.RED);
                    } else {
                        g2D.setColor(Color.BLACK);
                    }
                }
                drawComponentAndLinks(gc);
            }
        } else {
            for (JCGComponent gc : GCMPs.values()) {
                if (gc.getName().equals(selectedGCmpName)) {
                    g2D.setColor(Color.RED);
                } else {
                    g2D.setColor(Color.BLACK);
                }
                drawComponentAndLinks(gc);
            }
        }
        if (isLinkMode) {
            if (xEndDrag > 0 && yEndDrag > 0 && lineStartX > 0 && lineStartY > 0) {
                g2D.drawLine((int) lineStartX, (int) lineStartY, xEndDrag, yEndDrag);
            }
        }
    }

    public void setGridVisible(boolean gridVisible) {
        isGridVisible = gridVisible;
        repaint();
    }

    public void align() {
        for (JCGComponent com : GCMPs.values()) {
            com.setX(com.getGridX());
            com.setY(com.getGridY());
            for (JCGLink l : com.getLnks()) {
                if (l.getDestinationComponentName().equals(com.getName())) {
                    l.setEndX((int) com.getGridX());
                    l.setEndY((int) com.getGridY() + (int) h / 2);
                } else if (l.getSourceComponentName().equals(com.getName())) {
                    l.setStartX((int) com.getGridX() + (int) w);
                    // Use output port Y position if specified
                    JCGOutputPort port = JCGOutputPort.fromString(l.getSourceOutputPort());
                    if (port != null) {
                        l.setStartY((int) (com.getGridY() + h * port.getYFactor()));
                    } else {
                        l.setStartY((int) com.getGridY() + (int) h / 2);
                    }
                }
            }
        }
        repaint();
    }

    public ConcurrentHashMap<String, JCGComponent> getGCMPs() {
        return GCMPs;
    }

    public void dumpGCMPs() {
        for (JCGComponent com : GCMPs.values()) {
            System.out.println(com);
        }
    }

    public double getGridSize() {
        return gridSize;
    }

    public void resetGridFont() {
        gridSize = GRIDSIZE;
        fontSize = FONTSIZE;
    }

    public void setAllowedToMove(boolean b) {
        isAllowed2Move = b;
    }

    public boolean isAllowed2Move() {
        return isAllowed2Move;
    }

    public void gridOn() {
        isActiveGrid = true;
    }

    public void gridOff() {
        isActiveGrid = false;
    }

    public void groupOn() {
        isGroupMode = true;
        selectedGroup.clear();
        selectedGroupType = "undefined";
    }

    public void groupOff() {
        isGroupMode = false;
        selectedGroup.clear();
        selectedGroupType = "undefined";
        repaint();
    }

    public void groupReset() {
        groupOff();
        groupOn();
    }

    public void removeFromGroup() {
        selectedGroup.remove(GCMPs.get(selectedGCmpName));
        selectedGCmpName = "undefined";
        repaint();
    }


    public void linkModeOn() {
        isLinkMode = true;
    }

    public void linkModeOff() {
        isLinkMode = false;
    }

    public boolean isLinkMode() {
        return isLinkMode;
    }

    public void boxesOn() {
        isBoxesOn = true;
        repaint();
    }

    public void boxesOff() {
        isBoxesOn = false;
        repaint();
    }

    public double getW() {
        return w;
    }

    public double getH() {
        return h;
    }

    public void zoomOut() {
        if (zmv >= 0.25) {
            zmv = zmv - 0.25;
            zoomImage();
            if (zmv != 1.0) {
                zoom_out(0.25, false);
            } else {
                zoom_out(0.25, true);
            }
            repaint();
        }

    }

    public void zoomIn() {
        if (zmv <= 2.0) {
            zmv = zmv + 0.25;
            zoomImage();
            if (zmv != 1.0) {
                zoom_in(0.25, false);
            } else {
                zoom_in(0.25, true);
            }
            repaint();
        }
    }


    public void unZoom() {
        if (zmv > 1) {
            while (zmv != 1) {
                zoomOut();
            }
        } else if (zmv < 1) {
            while (zmv != 1) {
                zoomIn();
            }
        }
    }

    public String getSelectedGCmpName() {
        return selectedGCmpName;
    }

    public void setSelectedGCmpName(String selectedGCmpName) {
        this.selectedGCmpName = selectedGCmpName;
        repaint();
    }

    private void zoomImage() {
        if (zmv > 0) {
            AffineTransform scl = new AffineTransform();
            scl.scale(zmv, zmv);
            affineTransportOp = new AffineTransformOp(scl, AffineTransformOp.TYPE_BILINEAR);
        }
    }


    private void zoom_out(double zmv, boolean reset) {
        if (zmv > 0) {
            if (reset) {
                resetGridFont();
                font = new Font("Serif", Font.PLAIN, (int) fontSize);
                for (JCGComponent gc : GCMPs.values()) {
                    if (_unZoomGCMPs.containsKey(gc.getName())) {
                        JCoordinate c = _unZoomGCMPs.get(gc.getName());

                        gc.setX(c.getX());
                        gc.setY(c.getY());
                        gc.setPx(c.getPx());
                        gc.setPy(c.getPy());
                        gc.setW(c.getW());
                        gc.setH(c.getH());

                        for (JCGLink l : gc.getLnks()) {
                            if (l.getDestinationComponentName().equals(gc.getName())) {
                                l.setEndX(l.getEndX() + (l.getEndX() * zmv));
                                l.setEndY(l.getEndY() + (l.getEndY() * zmv));
                            } else if (l.getSourceComponentName().equals(gc.getName())) {
                                l.setStartX(l.getStartX() + (l.getStartX() * zmv));
                                l.setStartY(l.getStartY() + (l.getStartY() * zmv));
                            }
                        }
                    }
                }
            } else {
                gridSize = gridSize - gridSize * zmv;
                fontSize = fontSize - fontSize * zmv;
                font = new Font("Serif", Font.PLAIN, (int) fontSize);
//            x= x - (x*zmv);
//            y= y - (y*zmv);
//            w= w - (w*zmv);
//            h= h - (h*zmv);
//            px= px - (px*zmv);
//            py= py - (py*zmv);
                for (JCGComponent gc : GCMPs.values()) {

                    double x = gc.getX();
                    double y = gc.getY();
                    double w = gc.getW();
                    double h = gc.getH();
                    double px = gc.getPx();
                    double py = gc.getPy();
                    gc.setX(x - (x * zmv));
                    gc.setY(y - (y * zmv));
                    gc.setPx(px - (px * zmv));
                    gc.setPy(py - (py * zmv));
                    gc.setW(w - (w * zmv));
                    gc.setH(h - (h * zmv));

                    for (JCGLink l : gc.getLnks()) {
                        if (l.getDestinationComponentName().equals(gc.getName())) {
                            l.setEndX(l.getEndX() - (l.getEndX() * zmv));
                            l.setEndY(l.getEndY() - (l.getEndY() * zmv));
                        } else if (l.getSourceComponentName().equals(gc.getName())) {
                            l.setStartX(l.getStartX() - (l.getStartX() * zmv));
                            l.setStartY(l.getStartY() - (l.getStartY() * zmv));
                        }
                    }
                }
            }
            clearCanvas();
            repaint();
        }
    }

    private void zoom_in(double zmv, boolean reset) {
        if (zmv > 0) {
            if (reset) {
                resetGridFont();
                font = new Font("Serif", Font.PLAIN, (int) fontSize);
                for (JCGComponent gc : GCMPs.values()) {
                    if (_unZoomGCMPs.containsKey(gc.getName())) {
                        JCoordinate c = _unZoomGCMPs.get(gc.getName());

                        gc.setX(c.getX());
                        gc.setY(c.getY());
                        gc.setPx(c.getPx());
                        gc.setPy(c.getPy());
                        gc.setW(c.getW());
                        gc.setH(c.getH());

                        for (JCGLink l : gc.getLnks()) {
                            if (l.getDestinationComponentName().equals(gc.getName())) {
                                l.setEndX(l.getEndX() + (l.getEndX() * zmv));
                                l.setEndY(l.getEndY() + (l.getEndY() * zmv));
                            } else if (l.getSourceComponentName().equals(gc.getName())) {
                                l.setStartX(l.getStartX() + (l.getStartX() * zmv));
                                l.setStartY(l.getStartY() + (l.getStartY() * zmv));
                            }
                        }
                    }
                }
            } else {
                gridSize = gridSize + gridSize * zmv;
                fontSize = fontSize + fontSize * zmv;
                font = new Font("Serif", Font.PLAIN, (int) fontSize);
//            x= x + (x*zmv);
//            y= y + (y*zmv);
//            w= w + (w*zmv);
//            h= h + (h*zmv);
//            px= px + (px*zmv);
//            py= py + (py*zmv);
                for (JCGComponent gc : GCMPs.values()) {

                    double x = gc.getX();
                    double y = gc.getY();
                    double w = gc.getW();
                    double h = gc.getH();
                    double px = gc.getPx();
                    double py = gc.getPy();
                    gc.setX(x + (x * zmv));
                    gc.setY(y + (y * zmv));
                    gc.setPx(px + (px * zmv));
                    gc.setPy(py + (py * zmv));
                    gc.setW(w + (w * zmv));
                    gc.setH(h + (h * zmv));

                    for (JCGLink l : gc.getLnks()) {
                        if (l.getDestinationComponentName().equals(gc.getName())) {
                            l.setEndX(l.getEndX() + (l.getEndX() * zmv));
                            l.setEndY(l.getEndY() + (l.getEndY() * zmv));
                        } else if (l.getSourceComponentName().equals(gc.getName())) {
                            l.setStartX(l.getStartX() + (l.getStartX() * zmv));
                            l.setStartY(l.getStartY() + (l.getStartY() * zmv));
                        }
                    }
                }
            }
            clearCanvas();
            repaint();
        }
    }


    public void addgCmp(JCGComponent gc) {
        GCMPs.put(gc.getName(), gc);
        x = gc.getX();
        y = gc.getY();
        w = gc.getW();
        h = gc.getH();
        bufferedImage = gc.getImage();
        px = gc.getPx();
        py = gc.getPy();

        JCoordinate cor = new JCoordinate();
        cor.setX(x);
        cor.setY(y);
        cor.setW(w);
        cor.setH(h);
        cor.setPx(px);
        cor.setPy(py);
        _unZoomGCMPs.put(gc.getName(), cor);

        drawGComponent(gc.getName(), gc.getX(), gc.getY(), gc.getW(), gc.getH());
    }

    public void addCmp(JCGComponent gc) {
        GCMPs.put(gc.getName(), gc);
    }

    public void removeCmp(JCGComponent gc) {
        if (GCMPs.containsKey(gc.getName())) {
            JCGComponent c = GCMPs.get(gc.getName());
            GCMPs.remove(gc.getName(), c);
        }
        _unZoomGCMPs.remove(gc.getName());
    }

    public void clearGCMPs() {
        GCMPs.clear();
    }

    public JCGComponent defineGCmp() {
        for (JCGComponent gc : GCMPs.values()) {
            if (x1 > gc.getX() && x1 < (gc.getX() + gc.getW()) && y1 > gc.getY() && y1 < (gc.getY() + gc.getH())) {
                selectedGCmpName = gc.getName();
                bufferedImage = gc.getImage();
                x = gc.getX();
                y = gc.getY();
                px = gc.getPx();
                py = gc.getPy();
                return gc;
            }
        }
        return null;
    }


    private void defineLineStartXY(double x, double y) {
        for (JCGComponent gc : GCMPs.values()) {
            if (x > gc.getX() && x < (gc.getX() + gc.getW()) && y > gc.getY() && y < (gc.getY() + gc.getH())) {
                lineStartX = gc.getX() + gc.getW();
                lineStartGc = gc.getName();
                lineStartGcType = gc.getType();
                isLineStartGcStreaming = gc.isStreaming();
                selectedGCmpName = lineStartGc;

                // Only FPGA components have multiple output ports
                if (ACodaType.FPGA.name().equals(gc.getType())) {
                    // Determine which output port was clicked based on relative Y position
                    double relativeY = (y - gc.getY()) / gc.getH();
                    selectedOutputPort = JCGOutputPort.fromRelativeY(relativeY);
                    lineStartY = gc.getY() + gc.getH() * selectedOutputPort.getYFactor();
                } else {
                    // All other components have single centered output
                    selectedOutputPort = JCGOutputPort.OUT1;
                    lineStartY = gc.getY() + gc.getH() / 2;
                }
                return;
            } else {
                lineStartX = 0;
                lineStartY = 0;
                lineStartGc = "undefined";
                selectedOutputPort = JCGOutputPort.OUT1;
            }
        }
    }

    private void defineLineEndXY(double x, double y) {
        for (JCGComponent gc : GCMPs.values()) {
            if (x > gc.getX() && x < (gc.getX() + gc.getW()) && y > gc.getY() && y < (gc.getY() + gc.getH())) {
                lineEndX = gc.getX();
                lineEndY = gc.getY() + gc.getH() / 2;
                lineEndGc = gc.getName();
                lineEndGcType = gc.getType();
                isLineEndGcStreaming = gc.isStreaming();
                return;
            } else {
                lineEndX = 0;
                lineEndY = 0;
                lineEndGc = "undefined";
            }
        }
    }

    /**
     * Validates that a data link between two component types follows CODA data flow rules.
     * Data flows from frontend (ROC/FPGA/GT/TS) through aggregation (DC/PAGG/SAGG)
     * and building (PEB/SEB/EB) stages to backend (ER/FILE).
     * FPGA can connect to EJFAT, and EJFAT can connect to ERSAP.
     */
    private boolean isLinkAllowed(String startType, String endType) {
        boolean res = true;
        switch (ACodaType.getEnum(startType)) {
            case ROC:
            case GT:
            case TS:
                res = endType.equals(ACodaType.PEB.name()) ||
                        endType.equals(ACodaType.DC.name()) ||
                        endType.equals(ACodaType.EB.name()) ||
                        endType.equals(ACodaType.EJFAT.name()) ||
                        endType.equals(ACodaType.PAGG.name()) ||
                        endType.equals(ACodaType.SAGG.name()) ||
                        endType.equals(ACodaType.FILE.name());
                break;
            case FPGA:
                // FPGA can ONLY connect to EJFAT, PAGG, and SAGG
                res = endType.equals(ACodaType.EJFAT.name()) ||
                        endType.equals(ACodaType.PAGG.name()) ||
                        endType.equals(ACodaType.SAGG.name());
                break;
            case EJFAT:
                res = endType.equals(ACodaType.ERSAP.name()) ||
                        endType.equals(ACodaType.FILE.name());
                break;
            case ERSAP:
                res = endType.equals(ACodaType.ERSAP.name()) ||  // ERSAP can link to other ERSAP
                        endType.equals(ACodaType.ER.name()) ||
                        endType.equals(ACodaType.FILE.name()) ||
                        endType.equals(ACodaType.USR.name());
                break;
            case PAGG:
                res = endType.equals(ACodaType.SAGG.name()) ||
                        endType.equals(ACodaType.ER.name()) ||
                        endType.equals(ACodaType.USR.name()) ||
                        endType.equals(ACodaType.FILE.name());
                break;
            case DC:
                res = endType.equals(ACodaType.SEB.name()) ||
                        endType.equals(ACodaType.EJFAT.name()) ||
                        endType.equals(ACodaType.FILE.name());
                break;
            case EB:
            case PEB:
            case SEB:
            case SAGG:
                res = endType.equals(ACodaType.FILE.name()) ||
                        endType.equals(ACodaType.ER.name()) ||
                        endType.equals(ACodaType.USR.name());
                break;
            case ER:
                res = endType.equals(ACodaType.FILE.name()) ||
                        endType.equals(ACodaType.USR.name());
                break;
        }

        return res;

    }

    private void connectGComponents() {
        if ((int) lineStartX > 0 &&
                (int) lineStartY > 0 &&
                (int) lineEndX > 0 &&
                (int) lineEndY > 0 &&
                !lineStartGc.equals(lineEndGc) &&
                !lineStartGc.equals("undefined") &&
                !lineEndGc.equals("undefined") &&
                isLinkAllowed(lineStartGcType, lineEndGcType) &&
                !GCMPs.isEmpty()) {

            // Check if this is a specialized link type
            boolean isFpgaToEjfat = lineStartGcType.equals(ACodaType.FPGA.name()) &&
                                    lineEndGcType.equals(ACodaType.EJFAT.name());
            boolean isEjfatToErsap = lineStartGcType.equals(ACodaType.EJFAT.name()) &&
                                     lineEndGcType.equals(ACodaType.ERSAP.name());
            boolean isErsapToErsap = lineStartGcType.equals(ACodaType.ERSAP.name()) &&
                                     lineEndGcType.equals(ACodaType.ERSAP.name());

            // ERSAP components can only have a single input link
            if (ACodaType.ERSAP.name().equals(lineEndGcType)) {
                // Check if destination ERSAP already has an input link
                int inputLinkCount = 0;
                for (JCGLink l : GCMPs.get(lineEndGc).getLnks()) {
                    if (l.getDestinationComponentName().equals(lineEndGc)) {
                        inputLinkCount++;
                    }
                }
                if (inputLinkCount > 0) {
                    JOptionPane.showMessageDialog(me,
                            "ERSAP component '" + lineEndGc + "' already has an input link.\n" +
                            "ERSAP components can only have a single input.",
                            "Link Creation Error",
                            JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            // Generate link name - only FPGA includes port number for multi-port support
            String linkName;
            if (ACodaType.FPGA.name().equals(lineStartGcType)) {
                linkName = lineStartGc + "-" + selectedOutputPort.getPortNumber() + "_" + lineEndGc;
            } else {
                linkName = lineStartGc + "_" + lineEndGc;
            }

            // Look for existing link with the same name (same source, port, and destination)
            JCGLink existingLink = null;
            for (JCGLink l : GCMPs.get(lineEndGc).getLnks()) {
                if (l.getName().equals(linkName)) {
                    existingLink = l;
                    break;
                }
            }

            if (existingLink != null) {
                // Update existing link coordinates
                existingLink.setStartX((int) lineStartX);
                existingLink.setStartY((int) lineStartY);
                existingLink.setEndX((int) lineEndX);
                existingLink.setEndY((int) lineEndY);

                // ERSAP→ERSAP links don't show form, just repaint
                if (isErsapToErsap) {
                    repaint();
                } else {
                    // Open appropriate form based on component types (not link instance type)
                    // This handles cases where links were deserialized as generic JCGLink
                    if (isFpgaToEjfat) {
                        // Convert to JCGEjfatLink if needed
                        if (!(existingLink instanceof JCGEjfatLink)) {
                            JCGEjfatLink ejfatLink = convertToEjfatLink(existingLink);
                            GCMPs.get(lineStartGc).removeLnk(existingLink);
                            GCMPs.get(lineEndGc).removeLnk(existingLink);
                            GCMPs.get(lineStartGc).addLnk(ejfatLink);
                            GCMPs.get(lineEndGc).addLnk(ejfatLink);
                            existingLink = ejfatLink;
                        }
                        new FpgaToEjfatLinkForm(me, (JCGEjfatLink) existingLink, isEditable).setVisible(true);
                    } else if (isEjfatToErsap) {
                        // Convert to JCGErsapLink if needed
                        if (!(existingLink instanceof JCGErsapLink)) {
                            JCGErsapLink ersapLink = convertToErsapLink(existingLink);
                            GCMPs.get(lineStartGc).removeLnk(existingLink);
                            GCMPs.get(lineEndGc).removeLnk(existingLink);
                            GCMPs.get(lineStartGc).addLnk(ersapLink);
                            GCMPs.get(lineEndGc).addLnk(ersapLink);
                            existingLink = ersapLink;
                        }
                        new EjfatToErsapLinkForm(me, (JCGErsapLink) existingLink, isEditable).setVisible(true);
                    } else {
                        new SNLinkForm(me, existingLink, isEditable).setVisible(true);
                    }
                }
            } else {
                // Create new link of appropriate type
                JCGLink newLink;
                if (isFpgaToEjfat) {
                    newLink = new JCGEjfatLink();
                } else if (isEjfatToErsap) {
                    newLink = new JCGErsapLink();
                } else {
                    newLink = new JCGLink();
                }

                // Set common link properties
                newLink.setName(linkName);
                // Only FPGA components use multiple output ports
                if (ACodaType.FPGA.name().equals(lineStartGcType)) {
                    newLink.setSourceOutputPort(selectedOutputPort.name());
                } else {
                    newLink.setSourceOutputPort("");  // Non-FPGA components don't use port names
                }
                newLink.setStartX((int) lineStartX);
                newLink.setStartY((int) lineStartY);
                newLink.setEndX((int) lineEndX);
                newLink.setEndY((int) lineEndY);
                newLink.setSourceComponentName(GCMPs.get(lineStartGc).getName());
                newLink.setSourceComponentType(GCMPs.get(lineStartGc).getType());
                newLink.setDestinationComponentName(GCMPs.get(lineEndGc).getName());
                newLink.setDestinationComponentType(GCMPs.get(lineEndGc).getType());
                newLink.setSourceModuleName(GCMPs.get(lineStartGc).getModule().getName());
                newLink.setDestinationModuleName(GCMPs.get(lineEndGc).getModule().getName());

                // For ERSAP→ERSAP links, add directly without showing form
                if (isErsapToErsap) {
                    GCMPs.get(lineStartGc).addLnk(newLink);
                    GCMPs.get(lineEndGc).addLnk(newLink);
                    repaint();
                } else {
                    // Open appropriate form for other link types
                    if (newLink instanceof JCGEjfatLink) {
                        new FpgaToEjfatLinkForm(me, (JCGEjfatLink) newLink, isEditable).setVisible(true);
                    } else if (newLink instanceof JCGErsapLink) {
                        new EjfatToErsapLinkForm(me, (JCGErsapLink) newLink, isEditable).setVisible(true);
                    } else {
                        new SNLinkForm(me, newLink, isEditable).setVisible(true);
                    }
                }
            }
        }
    }

    /**
     * Converts a generic JCGLink to a JCGEjfatLink, copying all properties.
     * Used when a link was deserialized as a generic type but should be specialized.
     */
    private JCGEjfatLink convertToEjfatLink(JCGLink link) {
        JCGEjfatLink ejfatLink = new JCGEjfatLink();

        // Copy all JCGLink properties
        ejfatLink.setName(link.getName());
        ejfatLink.setStartX(link.getStartX());
        ejfatLink.setStartY(link.getStartY());
        ejfatLink.setEndX(link.getEndX());
        ejfatLink.setEndY(link.getEndY());

        ejfatLink.setSourceComponentName(link.getSourceComponentName());
        ejfatLink.setSourceComponentType(link.getSourceComponentType());
        ejfatLink.setSourceModuleName(link.getSourceModuleName());
        ejfatLink.setSourceOutputPort(link.getSourceOutputPort());
        ejfatLink.setSourceEndian(link.getSourceEndian());
        ejfatLink.setSourceCapacity(link.getSourceCapacity());
        ejfatLink.setSourceGroup(link.getSourceGroup());
        ejfatLink.setSourceStationName(link.getSourceStationName());
        ejfatLink.setSourcePosition(link.getSourcePosition());
        ejfatLink.setSourceIdFilter(link.isSourceIdFilter());
        ejfatLink.setSourceSendBuffer(link.getSourceSendBuffer());
        ejfatLink.setSourceRecvBuffer(link.getSourceRecvBuffer());
        ejfatLink.setSourceNoDelay(link.isSourceNoDelay());
        ejfatLink.setSourceOThreads(link.getSourceOThreads());
        ejfatLink.setSourceWThreads(link.getSourceWThreads());
        ejfatLink.setSourceTransportName(link.getSourceTransportName());

        ejfatLink.setDestinationComponentName(link.getDestinationComponentName());
        ejfatLink.setDestinationComponentType(link.getDestinationComponentType());
        ejfatLink.setDestinationModuleName(link.getDestinationModuleName());
        ejfatLink.setDestinationEndian(link.getDestinationEndian());
        ejfatLink.setDestinationCapacity(link.getDestinationCapacity());
        ejfatLink.setDestinationGroup(link.getDestinationGroup());
        ejfatLink.setDestinationStationName(link.getDestinationStationName());
        ejfatLink.setDestinationPosition(link.getDestinationPosition());
        ejfatLink.setDestinationIdFilter("on".equals(link.isDestinationIdFilter()));
        ejfatLink.setDestinationSendBuffer(link.getDestinationSendBuffer());
        ejfatLink.setDestinationRecvBuffer(link.getDestinationRecvBuffer());
        ejfatLink.setDestinationNoDelay(link.isDestinationNoDelay());
        ejfatLink.setDestinationIThreads(link.getDestinationIThreads());
        ejfatLink.setDestinationTransportName(link.getDestinationTransportName());

        // Copy EJFAT-specific properties if the link already has them
        if (link instanceof JCGEjfatLink) {
            JCGEjfatLink existingEjfatLink = (JCGEjfatLink) link;
            ejfatLink.setEjfatUri(existingEjfatLink.getEjfatUri());
            ejfatLink.setSenderIp(existingEjfatLink.getSenderIp());
        }

        return ejfatLink;
    }

    /**
     * Converts a generic JCGLink to a JCGErsapLink, copying all properties.
     * Used when a link was deserialized as a generic type but should be specialized.
     */
    private JCGErsapLink convertToErsapLink(JCGLink link) {
        JCGErsapLink ersapLink = new JCGErsapLink();

        // Copy all JCGLink properties
        ersapLink.setName(link.getName());
        ersapLink.setStartX(link.getStartX());
        ersapLink.setStartY(link.getStartY());
        ersapLink.setEndX(link.getEndX());
        ersapLink.setEndY(link.getEndY());

        ersapLink.setSourceComponentName(link.getSourceComponentName());
        ersapLink.setSourceComponentType(link.getSourceComponentType());
        ersapLink.setSourceModuleName(link.getSourceModuleName());
        ersapLink.setSourceOutputPort(link.getSourceOutputPort());
        ersapLink.setSourceEndian(link.getSourceEndian());
        ersapLink.setSourceCapacity(link.getSourceCapacity());
        ersapLink.setSourceGroup(link.getSourceGroup());
        ersapLink.setSourceStationName(link.getSourceStationName());
        ersapLink.setSourcePosition(link.getSourcePosition());
        ersapLink.setSourceIdFilter(link.isSourceIdFilter());
        ersapLink.setSourceSendBuffer(link.getSourceSendBuffer());
        ersapLink.setSourceRecvBuffer(link.getSourceRecvBuffer());
        ersapLink.setSourceNoDelay(link.isSourceNoDelay());
        ersapLink.setSourceOThreads(link.getSourceOThreads());
        ersapLink.setSourceWThreads(link.getSourceWThreads());
        ersapLink.setSourceTransportName(link.getSourceTransportName());

        ersapLink.setDestinationComponentName(link.getDestinationComponentName());
        ersapLink.setDestinationComponentType(link.getDestinationComponentType());
        ersapLink.setDestinationModuleName(link.getDestinationModuleName());
        ersapLink.setDestinationEndian(link.getDestinationEndian());
        ersapLink.setDestinationCapacity(link.getDestinationCapacity());
        ersapLink.setDestinationGroup(link.getDestinationGroup());
        ersapLink.setDestinationStationName(link.getDestinationStationName());
        ersapLink.setDestinationPosition(link.getDestinationPosition());
        ersapLink.setDestinationIdFilter("on".equals(link.isDestinationIdFilter()));
        ersapLink.setDestinationSendBuffer(link.getDestinationSendBuffer());
        ersapLink.setDestinationRecvBuffer(link.getDestinationRecvBuffer());
        ersapLink.setDestinationNoDelay(link.isDestinationNoDelay());
        ersapLink.setDestinationIThreads(link.getDestinationIThreads());
        ersapLink.setDestinationTransportName(link.getDestinationTransportName());

        // Copy ERSAP-specific properties if the link already has them
        if (link instanceof JCGErsapLink) {
            JCGErsapLink existingErsapLink = (JCGErsapLink) link;
            ersapLink.setErsapServiceName(existingErsapLink.getErsapServiceName());
            ersapLink.setStreamCount(existingErsapLink.getStreamCount());
        }

        return ersapLink;
    }


    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        g2D = (Graphics2D) g;
        g2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2D.setFont(font);
        if (curCursor != null)
            setCursor(curCursor);
        refresh();
    }

    public BufferedImage createBufferedImage(String fileName) {

//        File imageFile = new File(fileName);
        try {
            bufferedImage = ImageIO.read(getClass().getResource(fileName));
        } catch (IOException | IllegalArgumentException e) {
            System.out.println("Error loading " + fileName);
            System.out.println(e.toString());
        }
        return bufferedImage;
    }

    public void drawGrid(double gSize) {
        if (isGridVisible) {
            Color c = g2D.getColor();
            if (gSize <= 0) {
                return;
            } else if (gSize < 1) {
                gSize = 1.0;
            }
            g2D.setColor(Color.LIGHT_GRAY);
            for (int i = 0; i < getWidth(); i = i + (int) gSize) {
                g2D.drawLine(i, 0, i, getHeight());
            }
            for (int i = 0; i < getHeight(); i = i + (int) gSize) {
                g2D.drawLine(0, i, getWidth(), i);
            }
            g2D.setColor(c);
        }
    }

    /**
     * Draws the image on a Graphics2D context.
     *
     * @param x x of the image
     * @param y y of the image
     */

    private void drawImage(String compName, double x, double y) {
        JCGComponent cmp = GCMPs.get(compName);
        if (cmp == null) {
            System.out.println("Severe Error: null component. " + compName);
            return;
        }
        cmp.setImage(createBufferedImage(File.separator + "resources" + File.separator + cmp.getType() + ".png"));
        if (cmp.getImage() == null) {
            System.out.println("Severe Error: can not create component image. " + compName);
            return;
        }
        BufferedImage bi = affineTransportOp.filter(cmp.getImage(), null);
        g2D.drawRenderedImage(bi, AffineTransform.getTranslateInstance(x, y));
    }


    public void drawGComponent(String compName, double x, double y, double w, double h) {
        if (isBoxesOn) {
            rectangle = new Rectangle2D.Double(x, y, w, h);
            g2D.draw(rectangle);
        }
        g2D.drawString(compName, (int) x + 2, (int) (y + h - 2));

        if (compName.equals(selectedGCmpName)) {
            if (sourceNetworkInfo != null && !sourceNetworkInfo.isEmpty()) {
                int ly = 0;
                g2D.setFont(new Font("Serif", Font.PLAIN, (int) fontSize - 4));
                for (String s : sourceNetworkInfo) {
                    g2D.drawString(s, (int) ((x - 60 * zmv)), (int) ((y + ly)));
                    ly += 20 * zmv;
                }
                g2D.setFont(font);
            }
            if (destinationNetworkInfo != null && !destinationNetworkInfo.isEmpty()) {
                int ly = 0;
                g2D.setFont(new Font("Serif", Font.PLAIN, (int) fontSize - 4));
                for (String s : destinationNetworkInfo) {
                    g2D.drawString(s, (int) ((x + 100 * zmv)), (int) ((y + ly)));
                    ly += 20 * zmv;
                }
                g2D.setFont(font);
            }
        }

        drawImage(compName, x, y);

        // Draw output port indicators (only FPGA has 4 ports, others have 1)
        JCGComponent comp = GCMPs.get(compName);
        if (comp != null) {
            drawOutputPorts(comp.getType(), x, y, w, h);
        }
    }

    /**
     * Draws output port indicators on the right edge of a component.
     * FPGA components get 4 ports, all others get a single centered port.
     */
    private void drawOutputPorts(String componentType, double x, double y, double w, double h) {
        Color originalColor = g2D.getColor();
        g2D.setColor(Color.DARK_GRAY);
        int portRadius = 3;

        if (ACodaType.FPGA.name().equals(componentType)) {
            // FPGA has 4 output ports
            for (JCGOutputPort port : JCGOutputPort.values()) {
                int portY = (int) (y + h * port.getYFactor());
                int portX = (int) (x + w);
                g2D.fillOval(portX - portRadius, portY - portRadius, portRadius * 2, portRadius * 2);
            }
        } else {
            // All other components have a single centered output port
            int portY = (int) (y + h / 2);
            int portX = (int) (x + w);
            g2D.fillOval(portX - portRadius, portY - portRadius, portRadius * 2, portRadius * 2);
        }
        g2D.setColor(originalColor);
    }

    public void drawComponentAndLinks(JCGComponent gc) {
        drawGComponent(gc.getName(), gc.getX(), gc.getY(), gc.getW(), gc.getH());


        for (JCGLink l : gc.getLnks()) {
            double sx = 0.0;
            double sy = 0.0;
            double ex = 0.0;
            double ey = 0.0;
            // we must check if the components has been removed before drawing the link
            JCGComponent s = GCMPs.get(l.getSourceComponentName());
            if (s != null) {
                sx = s.getX() + s.getW();
                // Use output port Y position if specified, otherwise default to center
                JCGOutputPort port = JCGOutputPort.fromString(l.getSourceOutputPort());
                if (port != null) {
                    sy = s.getY() + s.getH() * port.getYFactor();
                } else {
                    sy = s.getY() + s.getH() / 2;
                }
            }
            JCGComponent d = GCMPs.get(l.getDestinationComponentName());
            if (d != null) {
                ex = d.getX();
                ey = d.getY() + gc.getH() / 2;
            }
            if (sx > 0 && sy > 0 && ex > 0 && ey > 0) {
                g2D.drawLine((int) sx, (int) sy, (int) ex, (int) ey);
            }
        }
    }

    public void componentDelete() {
        if (!isLinkMode && !selectedGCmpName.equals("undefined")) {
            g2D.setColor(g2D.getBackground());
            g2D.fill(new Rectangle.Double(x - 1, y - 1, w + 2, h + 2));
            g2D.setColor(Color.black);
            if (isGroupMode) {
                for (JCGComponent c : selectedGroup) {
                    _deleteComponent(c);
                    GCMPs.remove(c.getName());
                }
                groupReset();
            } else {
                JCGComponent c = GCMPs.get(selectedGCmpName);
                _deleteComponent(c);
                GCMPs.remove(selectedGCmpName);
            }
            repaint();
        }
    }

    private void _deleteComponent(JCGComponent c) {
        // recycle deleted component id
        for (JCGLink l : c.getLnks()) {
            if (l.getSourceComponentName().equals(c.getName())) {

                JCGComponent dc = GCMPs.get(l.getDestinationComponentName());
                ArrayList<JCGLink> removedLinks = new ArrayList<JCGLink>();

                for (JCGLink dl : dc.getLnks()) {
                    if (dl.getSourceComponentName().equals(c.getName()) ||
                            dl.getDestinationComponentName().equals(c.getName())) {
                        removedLinks.add(dl);
                    }
                }
                for (JCGLink rl : removedLinks) {
                    dc.removeLnk(rl);
                }
                GCMPs.put(dc.getName(), dc);
            }
            if (l.getDestinationComponentName().equals(c.getName())) {
                JCGComponent dc = GCMPs.get(l.getSourceComponentName());
                ArrayList<JCGLink> removedLinks = new ArrayList<JCGLink>();
                for (JCGLink dl : dc.getLnks()) {
                    if (dl.getSourceComponentName().equals(c.getName()) ||
                            dl.getDestinationComponentName().equals(c.getName())) {
                        removedLinks.add(dl);
                    }
                }
                for (JCGLink rl : removedLinks) {
                    dc.removeLnk(rl);
                }
                GCMPs.put(dc.getName(), dc);
            }
        }

    }

    public void removeAll() {
        for (JCGComponent c : GCMPs.values()) {
            if (g2D != null) {
                g2D.setColor(g2D.getBackground());
                g2D.fill(new Rectangle.Double(c.getX() - 1, c.getY() - 1, c.getW() + 2, c.getH() + 2));
                g2D.setColor(Color.black);
                c.removeLnks();
            }
            GCMPs.remove(c.getName());
        }
        repaint();
    }


    public void linkDeleteAll() {
        ArrayList<JCGLink> dl = new ArrayList<JCGLink>();
        for (JCGComponent c : GCMPs.values()) {

            ArrayList<JCGLink> removedLinks = new ArrayList<JCGLink>();

            for (JCGLink l : c.getLnks()) {
                if (l.getSourceComponentName().equals(selectedGCmpName)) {
                    removedLinks.add(l);
                    if (!l.getDestinationComponentName().equals("")) {
                        dl.add(l);
                    }
                }
            }
            for (JCGLink rl : removedLinks) {
                c.removeLnk(rl);
            }

        }
        if (!dl.isEmpty()) {
            for (JCGLink l : dl) {
                JCGComponent dcom = GCMPs.get(l.getDestinationComponentName());
                if (dcom != null) {
                    for (JCGLink ddl : dcom.getLnks()) {
                        if (ddl.getName().equals(l.getName())) {
                            dcom.removeLnk(ddl);
                            break;
                        }
                    }
                }
            }
        }
        repaint();
    }

    private void lkd(JCGComponent c, String lName) {
        String destCompLink = "undefined";
        JCGLink rl = null;
        for (JCGLink l : c.getLnks()) {
            if (l.getName().equals(lName)) {
                destCompLink = l.getName();
                rl = l;
                break;
            }
        }
        if (rl != null) {
            c.removeLnk(rl);
        }

        rl = null;
        if (!destCompLink.equals("undefined")) {
            JCGComponent dcom = GCMPs.get(destCompLink);
            if (dcom != null) {
                for (JCGLink dl : dcom.getLnks()) {
                    if (dl.getName().equals(destCompLink)) {
                        rl = dl;
                        break;
                    }
                }
                if (rl != null) {
                    dcom.removeLnk(rl);
                }
            }
        }
    }

    public void linkDelete(String lName) {
        for (JCGComponent c : GCMPs.values()) {
            lkd(c, lName);
        }
        repaint();
    }

    public void linkDelete2(String compName) {
        for (JCGComponent c : GCMPs.values()) {

            ArrayList<JCGLink> links2remove = new ArrayList<JCGLink>();
            ArrayList<JCGTransport> transports2remove = new ArrayList<JCGTransport>();
            ArrayList<String> componentLinks2remove = new ArrayList<String>();

            for (JCGLink l : c.getLnks()) {
                if (l.getName().contains(compName)) {
                    links2remove.add(l);
                    JCGComponent dcom = GCMPs.get(l.getDestinationComponentName());
                    for (JCGLink dl : dcom.getLnks()) {
                        if (dl.getName().contains(l.getName())) {
                            componentLinks2remove.add(dl.getName());
                            break;
                        }
                    }
                }
            }

            for (String ll : componentLinks2remove) {
                linkDelete(ll);
            }
            for (JCGTransport t : c.getTrnsports()) {
                if (t.getName().contains(compName)) {
                    transports2remove.add(t);
                }
            }
            for (JCGLink l : links2remove) {
                c.removeLnk(l);
            }
            for (JCGTransport t : transports2remove) {
                c.removeTrnsport(t);
            }
        }

        repaint();
    }

    public String[] getLinkNames() {
        ArrayList<String> al = new ArrayList<String>();
        for (JCGLink l : GCMPs.get(selectedGCmpName).getLnks()) {
            if (l.getSourceComponentName().equals(selectedGCmpName)) {
                al.add(l.getName());
            }
        }
        if (!al.isEmpty()) {
            return al.toArray(new String[al.size()]);
        } else {
            return null;
        }
    }

    public int getLinkCount() {
        int lc = 0;
        if (!selectedGCmpName.equals("undefined")) {
            for (JCGLink l : GCMPs.get(selectedGCmpName).getLnks()) {
                if (l.getSourceComponentName().equals(selectedGCmpName)) {
                    lc++;
                }
            }
        }
        return lc;
    }

    public void clearCanvas() {
        g2D.setColor(g2D.getBackground());
        g2D.fill(new Rectangle.Double(getX(), getY(), getWidth(), getHeight()));
        g2D.setColor(Color.black);
    }


    public boolean samePosition() {
        return px == x && py == y;
    }

    public void drawHighlightSquares(Graphics2D g2D, Rectangle2D r) {
        double x = r.getX();
        double y = r.getY();
        double w = r.getWidth();
        double h = r.getHeight();
        g2D.setColor(Color.black);

        g2D.fill(new Rectangle.Double(x - 3.0, y - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x + w * 0.5 - 3.0, y - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x + w - 3.0, y - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x - 3.0, y + h * 0.5 - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x + w - 3.0, y + h * 0.5 - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x - 3.0, y + h - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x + w * 0.5 - 3.0, y + h - 3.0, 6.0, 6.0));

        g2D.fill(new Rectangle.Double(x + w - 3.0, y + h - 3.0, 6.0, 6.0));
    }


    class MyMouseListener extends MouseAdapter {

        public void mousePressed(MouseEvent e) {
            isMousePressed = true;
            if (isLinkMode) {
                defineLineStartXY(e.getX(), e.getY());
                prevX = (int) lineStartX;
                prevY = (int) lineStartY;
            } else {
                sourceNetworkInfo.clear();
                destinationNetworkInfo.clear();
                x1 = e.getX();
                y1 = e.getY();
                JCGComponent cmp = defineGCmp();
                isMovable = cmp != null;
//                if(isMovable && isAllowed2Move){
                if (isMovable) {
                    JCGComponent gc = defineGCmp();
                    if (gc != null) {
                        if (gc.getLnks().isEmpty()) {
                            destinationNetworkInfo.add("To");
                            destinationNetworkInfo.add("None");
                        } else {
                            for (JCGLink l : gc.getLnks()) {
                                if (l.getSourceComponentName().equals(gc.getName())) {
                                    if (!destinationNetworkInfo.contains("To")) {
                                        destinationNetworkInfo.add("To");
                                    } else {
                                        destinationNetworkInfo.add("");
                                    }
//todo show more information about the transport
                                    if (GCMPs.containsKey(l.getDestinationComponentName())) {
                                        for (JCGTransport tr : GCMPs.get(l.getDestinationComponentName()).getTrnsports()) {
                                            if (tr.getName().equals(l.getDestinationTransportName())) {
                                                destinationNetworkInfo.add(tr.getTransClass());
                                                if (tr.getTransClass().equals("Et") ||
                                                        tr.getTransClass().equals("EmuSocket+Et")) {
                                                    destinationNetworkInfo.add(tr.getEtName());
                                                    destinationNetworkInfo.add(tr.getEtMethodCon());
                                                } else if (tr.getTransClass().equals("File")) {
                                                    destinationNetworkInfo.add(tr.getFileName());
                                                    destinationNetworkInfo.add(tr.getFileType());
                                                }
                                                break;
                                            }
                                        }
                                    }
                                } else if (l.getDestinationComponentName().equals(gc.getName())) {
                                    if (!sourceNetworkInfo.contains("From")) {
                                        sourceNetworkInfo.add("From");
                                    }
//todo show more information about the transport
                                    boolean noSourceTransport = true;
                                    if (GCMPs.containsKey(l.getSourceComponentName())) {
                                        for (JCGTransport tr : GCMPs.get(l.getSourceComponentName()).getTrnsports()) {
                                            if (tr.getName().equals(l.getSourceTransportName())) {
                                                sourceNetworkInfo.add(l.getSourceComponentName());
                                                noSourceTransport = false;
                                                break;
                                            }
                                        }
                                        if (noSourceTransport) {
                                            sourceNetworkInfo.add(l.getSourceComponentName());
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            me.repaint();
        }

        public void mouseReleased(MouseEvent e) {
            isMousePressed = false;
            xEndDrag = 0;
            yEndDrag = 0;
            if (isLinkMode) {
                defineLineEndXY(e.getX(), e.getY());
                connectGComponents();
            } else {
                // clear link info
                int sl = sourceNetworkInfo.size();
                int dl = destinationNetworkInfo.size();
                sourceNetworkInfo.clear();
                destinationNetworkInfo.clear();
                for (int i = 0; i < sl; i++) {
                    sourceNetworkInfo.add("");
                }
                for (int i = 0; i < dl; i++) {
                    destinationNetworkInfo.add("");
                }
            }
            me.repaint();
        }

        public void mouseClicked(MouseEvent e) {
            if (isMovable && !isLinkMode) {
                if (e.getClickCount() >= 2) {
                    JCGComponent gc = defineGCmp();
                    if (gc != null) {
                        if (gc.getType().equals(ACodaType.FILE.name())) {
                            JCGLink gle = null;
                            for (JCGLink l : GCMPs.get(gc.getName()).getLnks()) {
                                if (l.getDestinationComponentName().equals(gc.getName())) {
                                    gle = l;
                                    break;
                                }
                            }
                            if (gle != null) {
                                new SOutputForm(me, gc, gle, isEditable).setVisible(true);
                            } else {
                                new SOutputForm(me, gc, isEditable).setVisible(true);
                            }
//                        else if (gc.getType().equals(ACodaType.FCS.name())){
//                            new FCSForm(me,gc,isEditable);
//                        }
                        } else {
                            new SComponentForm(me, gc, isEditable);
                        }
                    } else {
                        System.out.println("Error: gc = null");
                    }
                } else {
                    // single click if it is group mode will add to the list of groped components
                    if (isGroupMode) {
                        JCGComponent gc = defineGCmp();
                        if (gc != null) {
                            if (selectedGroup.isEmpty()) {
                                selectedGroupType = gc.getType();
                            }
                            if (gc.getType().equals(selectedGroupType)) {
                                selectedGroup.add(gc);
                            }
                        }
                    }

                }
            }
        }

    }

    class MyMouseMotionListener extends MouseMotionAdapter {

        public void mouseDragged(MouseEvent e) {
            if (!isLinkMode && isMovable && isAllowed2Move && e.getX() > 0 && e.getY() > 0) {
                int x2 = e.getX();
                int y2 = e.getY();
                x = x + x2 - x1;
                y = y + y2 - y1;
                x1 = x2;
                y1 = y2;
                if (GCMPs.containsKey(selectedGCmpName)) {
                    _x = (int) (x / gridSize) * gridSize;
                    _y = (int) (y / gridSize) * gridSize;
                    if (isActiveGrid) {
                        GCMPs.get(selectedGCmpName).setX(_x);
                        GCMPs.get(selectedGCmpName).setY(_y);
                        GCMPs.get(selectedGCmpName).setGridX(_x);
                        GCMPs.get(selectedGCmpName).setGridY(_y);

                        _unZoomGCMPs.get(selectedGCmpName).setX(_x);
                        _unZoomGCMPs.get(selectedGCmpName).setY(_y);

                        for (JCGLink l : GCMPs.get(selectedGCmpName).getLnks()) {
                            if (l.getDestinationComponentName().equals(selectedGCmpName)) {
                                l.setEndX((int) _x);
                                l.setEndY((int) _y + (int) h / 2);
                            } else if (l.getSourceComponentName().equals(selectedGCmpName)) {
                                l.setStartX((int) _x + (int) w);
                                // Use output port Y position if specified
                                JCGOutputPort port = JCGOutputPort.fromString(l.getSourceOutputPort());
                                if (port != null) {
                                    l.setStartY((int) (_y + h * port.getYFactor()));
                                } else {
                                    l.setStartY((int) _y + (int) h / 2);
                                }
                            }
                        }
                    } else {
                        GCMPs.get(selectedGCmpName).setX(x);
                        GCMPs.get(selectedGCmpName).setY(y);
                        GCMPs.get(selectedGCmpName).setGridX(_x);
                        GCMPs.get(selectedGCmpName).setGridY(_y);

                        _unZoomGCMPs.get(selectedGCmpName).setX(_x);
                        _unZoomGCMPs.get(selectedGCmpName).setY(_y);

                        for (JCGLink l : GCMPs.get(selectedGCmpName).getLnks()) {
                            if (l.getDestinationComponentName().equals(selectedGCmpName)) {
                                l.setEndX((int) x);
                                l.setEndY((int) y + (int) h / 2);
                            } else if (l.getSourceComponentName().equals(selectedGCmpName)) {
                                l.setStartX((int) x + (int) w);
                                // Use output port Y position if specified
                                JCGOutputPort port = JCGOutputPort.fromString(l.getSourceOutputPort());
                                if (port != null) {
                                    l.setStartY((int) (y + h * port.getYFactor()));
                                } else {
                                    l.setStartY((int) y + (int) h / 2);
                                }
                            }
                        }
                    }
                }
            } else if (isLinkMode) {
                xEndDrag = e.getX();
                yEndDrag = e.getY();
            }
            me.repaint();
        }

        public void mouseMoved(MouseEvent e) {
            if (!isLinkMode && isMovable && isAllowed2Move && e.getX() > 0 && e.getY() > 0 && rectangle != null) {
                if (rectangle.contains(e.getX(), e.getY())) {
                    curCursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
                } else {
                    curCursor = Cursor.getDefaultCursor();
                }
            }
        }

    }

}