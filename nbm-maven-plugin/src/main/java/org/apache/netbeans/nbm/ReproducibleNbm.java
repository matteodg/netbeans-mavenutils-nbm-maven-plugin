/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.netbeans.nbm;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Enumeration;
import java.util.TimeZone;
import java.util.regex.Pattern;
import org.apache.commons.compress.archivers.zip.X000A_NTFS;
import org.apache.commons.compress.archivers.zip.X5455_ExtendedTimestamp;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.archivers.zip.ZipShort;

/**
 * Makes the NBM output depend on {@code project.build.outputTimestamp} instead of the clock.
 * The NetBeans harness tasks ({@code genlist}, {@code makenbm}) have no option for this, so these
 * helpers fix their input and output.
 */
final class ReproducibleNbm {

    private static final String UPDATE_TRACKING = "update_tracking";

    private static final Pattern INSTALL_TIME = Pattern.compile("install_time=\"\\d+\"");

    private ReproducibleNbm() {
    }

    /**
     * Deletes the update tracking files of a previous build. {@code genlist} lists the files of the
     * cluster with their CRC before it writes the new tracking file, so a tracking file left by a
     * previous build would be listed with the CRC of its old content.
     *
     * @param clusterDir the cluster folder of this module, for example {@code target/nbm/clusters/extra}
     * @throws IOException if a file cannot be deleted
     */
    static void deleteUpdateTracking(File clusterDir) throws IOException {
        File[] files = new File(clusterDir, UPDATE_TRACKING).listFiles((dir, name) -> name.endsWith(".xml"));
        if (files != null) {
            for (File file : files) {
                Files.delete(file.toPath());
            }
        }
    }

    /**
     * Sets {@code install_time} in the update tracking files that {@code genlist} wrote; it uses the
     * current time.
     *
     * @param clusterDir the cluster folder of this module
     * @param time the install time to write
     * @throws IOException if a file cannot be read or written
     */
    static void setInstallTime(File clusterDir, Instant time) throws IOException {
        File[] files = new File(clusterDir, UPDATE_TRACKING).listFiles((dir, name) -> name.endsWith(".xml"));
        if (files == null) {
            return;
        }
        String installTime = "install_time=\"" + time.toEpochMilli() + "\"";
        for (File file : files) {
            String xml = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            String fixed = INSTALL_TIME.matcher(xml).replaceAll(installTime);
            if (!fixed.equals(xml)) {
                Files.write(file.toPath(), fixed.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    /**
     * Sets the time of every entry in a zip file. The compressed data of each entry is copied as it is,
     * so the content and a jar signature stay the same.
     *
     * @param zip the zip file to change in place
     * @param time the entry time; like {@code maven-archiver}, the local DOS time fields show it in UTC
     * @throws IOException if the zip file cannot be read or written
     */
    static void setEntryTimes(File zip, Instant time) throws IOException {
        long millis = time.toEpochMilli();
        long dosTime = millis - TimeZone.getDefault().getOffset(millis);
        File tmp = new File(zip.getParentFile(), zip.getName() + ".tmp");
        try (ZipFile in = ZipFile.builder().setFile(zip).get();
                ZipArchiveOutputStream out = new ZipArchiveOutputStream(tmp)) {
            Enumeration<ZipArchiveEntry> entries = in.getEntriesInPhysicalOrder();
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                ZipArchiveEntry copy = new ZipArchiveEntry(entry);
                removeExtraField(copy, X5455_ExtendedTimestamp.HEADER_ID);
                removeExtraField(copy, X000A_NTFS.HEADER_ID);
                copy.setTime(dosTime);
                try (InputStream raw = in.getRawInputStream(entry)) {
                    out.addRawArchiveEntry(copy, raw);
                }
            }
        }
        Files.move(tmp.toPath(), zip.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void removeExtraField(ZipArchiveEntry entry, ZipShort headerId) {
        if (entry.getExtraField(headerId) != null) {
            entry.removeExtraField(headerId);
        }
    }
}
