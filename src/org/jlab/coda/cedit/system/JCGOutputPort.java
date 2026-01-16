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

package org.jlab.coda.cedit.system;

/**
 * Enumeration of named output ports for multi-output component support.
 * Each port has a vertical position factor that determines its Y coordinate
 * relative to the component height on the canvas.
 *
 * <p>Visual layout on component (right edge):
 * <pre>
 *   +------------+
 *   |            |--o OUT1 (12.5% from top)
 *   |            |--o OUT2 (37.5% from top)
 *   | Component  |--o OUT3 (62.5% from top)
 *   |            |--o OUT4 (87.5% from top)
 *   +------------+
 * </pre>
 */
public enum JCGOutputPort {
    OUT1(0, 0.125),   // Top output
    OUT2(1, 0.375),   // Upper-middle
    OUT3(2, 0.625),   // Lower-middle
    OUT4(3, 0.875);   // Bottom output

    private final int index;
    private final double yFactor;  // Multiplier for component height

    JCGOutputPort(int index, double yFactor) {
        this.index = index;
        this.yFactor = yFactor;
    }

    public int getIndex() {
        return index;
    }

    /**
     * Returns the 1-based port number (1-4) for link naming convention.
     */
    public int getPortNumber() {
        return index + 1;
    }

    /**
     * Returns the Y position factor (0.0-1.0) for this port relative to component height.
     */
    public double getYFactor() {
        return yFactor;
    }

    /**
     * Get output port by index (0-3).
     */
    public static JCGOutputPort fromIndex(int i) {
        for (JCGOutputPort p : values()) {
            if (p.index == i) return p;
        }
        return OUT1;
    }

    /**
     * Get output port from string name, returns null if invalid.
     */
    public static JCGOutputPort fromString(String name) {
        if (name == null || name.isEmpty()) return null;
        try {
            return valueOf(name.toUpperCase().trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Detect which output port corresponds to a click position.
     * @param relativeY Y position relative to component (0.0 = top, 1.0 = bottom)
     */
    public static JCGOutputPort fromRelativeY(double relativeY) {
        if (relativeY < 0.25) return OUT1;
        if (relativeY < 0.50) return OUT2;
        if (relativeY < 0.75) return OUT3;
        return OUT4;
    }
}
