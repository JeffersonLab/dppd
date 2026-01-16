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

package org.jlab.coda.cedit.util;

import org.jlab.coda.cedit.system.ACodaType;
import org.jlab.coda.cedit.system.JCGComponent;
import org.jlab.coda.cedit.system.JCGLink;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

/**
 * Utility to export ERSAP component linkage sequences to YAML format.
 * Extracts ERSAP→ERSAP link chains and writes them to a YAML file in $COOL_HOME.
 */
public class ErsapSequenceYamlWriter {

    /**
     * Exports all ERSAP link sequences to a YAML file.
     *
     * @param components Map of all components in the configuration
     * @param configName Name of the configuration (used for filename)
     * @param coolHome   Path to $COOL_HOME directory
     * @return true if export was successful, false otherwise
     */
    public static boolean exportErsapSequences(Map<String, JCGComponent> components,
                                                String configName,
                                                String coolHome) {
        System.out.println("=== ErsapSequenceYamlWriter.exportErsapSequences called ===");
        System.out.println("Config name: " + configName);
        System.out.println("COOL_HOME: " + coolHome);
        System.out.println("Total components: " + (components != null ? components.size() : "null"));

        if (components == null || configName == null || coolHome == null) {
            System.err.println("ERROR: Null parameter passed to exportErsapSequences");
            return false;
        }

        // Find all ERSAP components
        List<JCGComponent> ersapComponents = new ArrayList<>();
        for (JCGComponent comp : components.values()) {
            if (ACodaType.ERSAP.name().equals(comp.getType())) {
                ersapComponents.add(comp);
                System.out.println("Found ERSAP component: " + comp.getName());
            }
        }

        System.out.println("Total ERSAP components found: " + ersapComponents.size());

        // Build ERSAP link chains
        List<List<String>> sequences = buildErsapSequences(ersapComponents);
        System.out.println("Total sequences built: " + sequences.size());

        // Write to YAML file in config directory: $COOL_HOME/exp-1/config/Control/<config_name>/ersap_services.yaml
        File configDir = new File(coolHome + File.separator + "exp-1" + File.separator + "config" +
                                  File.separator + "Control" + File.separator + configName);

        // Create directory if it doesn't exist
        if (!configDir.exists()) {
            configDir.mkdirs();
            System.out.println("Created directory: " + configDir.getAbsolutePath());
        }

        File outputFile = new File(configDir, "ersap_services.yaml");
        System.out.println("Writing YAML to: " + outputFile.getAbsolutePath());

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputFile))) {
            writer.write("# ERSAP Component Link Sequences\n");
            writer.write("# Configuration: " + configName + "\n");
            writer.write("# Generated: " + new Date() + "\n");
            writer.write("\n");

            if (ersapComponents.isEmpty()) {
                writer.write("# No ERSAP components in this configuration\n");
                writer.write("ersap_sequences: []\n");
            } else {
                writer.write("ersap_sequences:\n");
                if (sequences.isEmpty()) {
                    writer.write("  # No ERSAP link sequences found (no ERSAP→ERSAP links)\n");
                } else {
                    for (int i = 0; i < sequences.size(); i++) {
                        List<String> sequence = sequences.get(i);
                        writer.write("  - sequence: " + (i + 1) + "\n");
                        writer.write("    components:\n");
                        for (String compName : sequence) {
                            writer.write("      - " + compName + "\n");
                        }
                    }
                }
            }

            System.out.println("SUCCESS: Exported ERSAP sequences to: " + outputFile.getAbsolutePath());
            return true;

        } catch (IOException e) {
            System.err.println("ERROR: Failed to write ERSAP sequences to YAML: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Builds ordered sequences of ERSAP components based on their links.
     * Each sequence represents a chain of ERSAP→ERSAP connections.
     */
    private static List<List<String>> buildErsapSequences(List<JCGComponent> ersapComponents) {
        List<List<String>> sequences = new ArrayList<>();
        Set<String> visited = new HashSet<>();

        // Build adjacency map for ERSAP→ERSAP links
        Map<String, List<String>> ersapLinks = new HashMap<>();
        for (JCGComponent comp : ersapComponents) {
            ersapLinks.put(comp.getName(), new ArrayList<>());
        }

        for (JCGComponent comp : ersapComponents) {
            for (JCGLink link : comp.getLnks()) {
                if (link.getSourceComponentName().equals(comp.getName()) &&
                    ACodaType.ERSAP.name().equals(link.getDestinationComponentType())) {
                    ersapLinks.get(comp.getName()).add(link.getDestinationComponentName());
                }
            }
        }

        // Find all sequences by traversing from components with no ERSAP inputs
        for (JCGComponent comp : ersapComponents) {
            if (!visited.contains(comp.getName()) && isSequenceStart(comp, ersapComponents)) {
                List<String> sequence = new ArrayList<>();
                traverseSequence(comp.getName(), ersapLinks, visited, sequence);
                if (!sequence.isEmpty()) {
                    sequences.add(sequence);
                }
            }
        }

        // Catch any isolated cycles or remaining components
        for (JCGComponent comp : ersapComponents) {
            if (!visited.contains(comp.getName())) {
                List<String> sequence = new ArrayList<>();
                traverseSequence(comp.getName(), ersapLinks, visited, sequence);
                if (!sequence.isEmpty()) {
                    sequences.add(sequence);
                }
            }
        }

        return sequences;
    }

    /**
     * Checks if a component is a potential start of an ERSAP sequence
     * (i.e., has no incoming ERSAP links or comes from non-ERSAP component).
     */
    private static boolean isSequenceStart(JCGComponent comp, List<JCGComponent> ersapComponents) {
        for (JCGComponent other : ersapComponents) {
            for (JCGLink link : other.getLnks()) {
                if (link.getSourceComponentName().equals(other.getName()) &&
                    link.getDestinationComponentName().equals(comp.getName()) &&
                    ACodaType.ERSAP.name().equals(link.getSourceComponentType())) {
                    return false; // Has an incoming ERSAP link
                }
            }
        }
        return true;
    }

    /**
     * Traverses an ERSAP sequence starting from the given component.
     */
    private static void traverseSequence(String currentComp,
                                         Map<String, List<String>> ersapLinks,
                                         Set<String> visited,
                                         List<String> sequence) {
        if (visited.contains(currentComp)) {
            return; // Avoid cycles
        }

        visited.add(currentComp);
        sequence.add(currentComp);

        // Follow all outgoing ERSAP links
        List<String> destinations = ersapLinks.get(currentComp);
        if (destinations != null) {
            for (String dest : destinations) {
                traverseSequence(dest, ersapLinks, visited, sequence);
            }
        }
    }
}
