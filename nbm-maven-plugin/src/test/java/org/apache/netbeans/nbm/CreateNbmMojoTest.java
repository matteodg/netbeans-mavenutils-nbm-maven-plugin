/*
 * Copyright 2024 The Apache Software Foundation.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.netbeans.nbm;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoExtension;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.MavenProject;
import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.apache.netbeans.nbm.handlers.NbmApplicationArtifactHandler;
import org.apache.netbeans.nbm.stubs.MavenProjectWithOutputTimestampStub;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.internal.impl.DefaultLocalPathComposer;
import org.eclipse.aether.internal.impl.SimpleLocalRepositoryManagerFactory;
import org.eclipse.aether.repository.LocalRepository;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 *
 */
@MojoTest
class CreateNbmMojoTest {

    /** The nbm build folder of the nbm-nbm-reproducible test project. */
    private static final String REPRODUCIBLE_NBM_DIR = "target/test-harness/project-nbm-nbm-reproducible/target/nbm";

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-pom/plugin-config.xml")
    void testInvalidPackaging(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createnbmmojo.execute();
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "my.group.my-artifact")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm/notexisting.help")

    void testValidPackaging(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm");
        createnbmmojo.execute();
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-withcontent/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "my.group.my-artifact")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-withcontent/notexisting.help")
    void testValidPackagingWithContent(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm-withcontent");
        createnbmmojo.execute();
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-withcontent-site/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "my.group.my-artifact")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "distributionUrl", value = "https://bit.netbeans.org/testme")

    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-withcontent-site/notexisting.help")

    void testValidPackagingWithContentSite(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm-withcontent-site");
        createnbmmojo.execute();
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-withcontent-site/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "my.group.my-artifact")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "distributionUrl", value = "id::default::url")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-withcontent-site/notexisting.help")

    void testValidPackagingWithContentSiteAlt(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        MojoExtension.setVariableValueToObject(createnbmmojo, "session", newTestMavenSession());
        createDummyJarApp("project-nbm-nbm-withcontent-site");
        createnbmmojo.execute();
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-reproducible/plugin-config.xml")
    // same as OpenIDE-Module in the dummy jar, as in a real module
    @MojoParameter(name = "codeNameBase", value = "test")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-reproducible/notexisting.help")
    void testInstallTimeFromOutputTimestamp(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm-reproducible");

        createnbmmojo.execute();

        String tracking = readReproducibleUpdateTracking();
        long expected = Instant.parse(MavenProjectWithOutputTimestampStub.OUTPUT_TIMESTAMP).toEpochMilli();
        assertTrue(tracking.contains("install_time=\"" + expected + "\""),
                "install_time comes from project.build.outputTimestamp: " + tracking);
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-reproducible/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "test")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-reproducible/notexisting.help")
    void testIncrementalNbmHasNoStaleUpdateTracking(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm-reproducible");

        createnbmmojo.execute();
        // the second run finds the update_tracking file that the first run left in the cluster
        createnbmmojo.execute();

        String tracking = readReproducibleUpdateTracking();
        // makenbm packs the files that the tracking file lists; a stale copy listed itself
        assertFalse(tracking.contains("name=\"update_tracking/"),
                "update tracking does not list a stale copy of itself: " + tracking);
        try (ZipFile zip = new ZipFile(reproducibleNbm())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                assertFalse(entry.getName().startsWith("netbeans/update_tracking/"),
                        "like a clean build, the nbm has no update tracking: " + entry.getName());
            }
        }
    }

    @Test
    @InjectMojo(goal = "nbm", pom = "src/test/resources/unit/nbm-nbm-reproducible/plugin-config.xml")
    @MojoParameter(name = "codeNameBase", value = "test")
    @MojoParameter(name = "finalName", value = "foo")
    @MojoParameter(name = "nbmJavahelpSource", value = "${project.basedir}/target/test-classes/unit/nbm-nbm-reproducible/notexisting.help")
    void testReproducibleNbmWithOutputTimestamp(CreateNbmMojo createnbmmojo) throws Exception {
        assertNotNull(createnbmmojo);
        createDummyJarApp("project-nbm-nbm-reproducible");
        File nbm = reproducibleNbm();

        createnbmmojo.execute();
        byte[] first = Files.readAllBytes(nbm.toPath());
        // wait past the 2 s resolution of zip entry times, so that a time from the clock would differ
        Thread.sleep(2100);
        createnbmmojo.execute();
        byte[] second = Files.readAllBytes(nbm.toPath());

        assertArrayEquals(first, second, "two builds with the same project.build.outputTimestamp give the same nbm");
        try (ZipFile zip = new ZipFile(nbm)) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                assertEquals(Instant.parse(MavenProjectWithOutputTimestampStub.OUTPUT_TIMESTAMP),
                        localDosTimeAsUtc(entry), "entry time of " + entry.getName());
            }
        }
    }

    /** The local DOS time fields of the entry, read as UTC (as maven-archiver writes them). */
    private static Instant localDosTimeAsUtc(ZipEntry entry) {
        return entry.getTimeLocal().toInstant(ZoneOffset.UTC);
    }

    /** The nbm file of the nbm-nbm-reproducible test project. */
    private static File reproducibleNbm() {
        return new File(MojoExtension.getBasedir(), REPRODUCIBLE_NBM_DIR + "/foo.nbm");
    }

    /** The update tracking file that genlist wrote in the cluster of the nbm-nbm-reproducible test project. */
    private static String readReproducibleUpdateTracking() throws IOException {
        File trackingFile = new File(MojoExtension.getBasedir(), REPRODUCIBLE_NBM_DIR + "/clusters/extra/update_tracking/test.xml");
        return new String(Files.readAllBytes(trackingFile.toPath()), StandardCharsets.UTF_8);
    }

    private void createDummyJarApp(String folder) throws IOException {
        File file = new File(MojoExtension.getBasedir(), "target/test-harness/" + folder + "/target/foo.jar");
        file.getParentFile().mkdirs();
        file.createNewFile();
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(new Attributes.Name("OpenIDE-Module"), "test");
        manifest.getMainAttributes().put(new Attributes.Name("OpenIDE-Module-Name"), "test");
        manifest.getMainAttributes().put(new Attributes.Name("OpenIDE-Module-Specification-Version"), "test");
        try (FileOutputStream fos = new FileOutputStream(file); JarOutputStream jos = new JarOutputStream(fos, manifest);) {
            JarEntry jarAdd = new JarEntry("entry1");
            jos.putNextEntry(jarAdd);
            jos.closeEntry();
        }
    }

    // overrides
    protected MavenSession newTestMavenSession() {
        try {
            MavenProject project = new MavenProject();
            project.setPackaging(NbmApplicationArtifactHandler.NAME);
            project.setArtifacts(Collections.emptySet());
            project.setDependencyArtifacts(Collections.emptySet());

            DefaultRepositorySystemSession repoSession = MavenRepositorySystemUtils.newSession();
            repoSession.setLocalRepositoryManager(new SimpleLocalRepositoryManagerFactory(new DefaultLocalPathComposer()).newInstance(repoSession, new LocalRepository("")));
            MavenSession session = Mockito.mock(MavenSession.class);
            session.setCurrentProject(project);
            session.setProjects(Arrays.asList(project));
            return session;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
