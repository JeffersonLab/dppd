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
 * Enumeration of CODA DAQ component types with their default priorities.
 * Priority values determine component ordering in the state machine transition sequence
 * (lower values transition first during downloads, higher values first during ends).
 *
 * <p>Component categories:
 * <ul>
 *   <li>Frontend (ROC-like): ROC, FPGA, GT, TS - hardware readout controllers</li>
 *   <li>Data flow: DC (Data Concentrator), PEB/SEB (Event Builders), PAGG/SAGG (Aggregators)</li>
 *   <li>Backend: ER (Event Recorder), EJFAT (load balancer), FILE (output)</li>
 *   <li>Processing: ERSAP (stream processing actor)</li>
 *   <li>Control: USR (user process), SMS, RCS</li>
 * </ul>
 */
public enum ACodaType {
    USR   (10),    // User-defined process
    ERSAP (110),   // ERSAP stream processing actor (receives from EJFAT only)
    WNC   (210),   // (reserved)
    ER    (310),   // Event Recorder
    FCS   (410),   // Farm Control System
    PEB   (510),   // Primary Event Builder
    PAGG  (560),   // Primary Aggregator
    SEB   (610),   // Secondary Event Builder
    SAGG  (660),   // Secondary Aggregator
    EB    (710),   // Event Builder (generic)
    EJFAT (50),    // EJFAT load balancer (FPGA input, ERSAP output)
    DC    (910),   // Data Concentrator
    ROC   (1010),  // Readout Controller
    FPGA  (1060),  // FPGA-based readout
    GT    (1110),  // Global Trigger
    TS    (1210),  // Trigger Supervisor
    SMS   (1310),  // Session Management Service
    RCS   (1410),  // Run Control Service
    FILE  (1510);  // File output destination

    private int p;

    ACodaType(int s){
        p = s;
    }

    public int priority(){
        return p;
    }


    public static ACodaType getEnum(String type){
        for(ACodaType dt: ACodaType.values()){
            if (dt.name().equalsIgnoreCase(type.trim())) return dt;
        }
        return null;
    }

}
