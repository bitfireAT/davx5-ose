/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package davx5.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath
import org.gradle.kotlin.dsl.registerTransform
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * ical4j ≥ 4.5.1 contains Groovy extension classes compiled with `invokedynamic`, which D8
 * can't convert for minSdk < 26 ("Invoke-customs are only supported starting with Android O").
 * We don't use these classes, so we remove them from the ical4j JAR.
 *
 * Implemented as artifact transform that's applied to every resolvable configuration of the project.
 */
internal fun Project.configureIcal4jGroovyStripping() {
    val stripped = Attribute.of("davx5.ical4j.groovy-stripped", Boolean::class.javaObjectType)

    dependencies.attributesSchema.attribute(stripped)
    dependencies.artifactTypes.getByName(ArtifactTypeDefinition.JAR_TYPE).attributes.attribute(stripped, false)

    dependencies.registerTransform(StripIcal4jGroovyAction::class) {
        from.attribute(stripped, false).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
        to.attribute(stripped, true).attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, ArtifactTypeDefinition.JAR_TYPE)
    }

    configurations.configureEach {
        if (isCanBeResolved)
            attributes.attribute(stripped, true)
    }
}

abstract class StripIcal4jGroovyAction : TransformAction<TransformParameters.None> {

    @get:InputArtifact
    @get:Classpath
    abstract val inputArtifact: Provider<FileSystemLocation>

    override fun transform(outputs: TransformOutputs) {
        val input = inputArtifact.get().asFile
        if (!input.name.startsWith("ical4j-") || !input.name.endsWith(".jar")) {
            outputs.file(input)
            return
        }

        val output = outputs.file(input.name)
        ZipFile(input).use { zip ->
            val toRemove = zip.entries().asSequence().filter { shouldRemove(it) }.toList()
            if (toRemove.isEmpty()) {
                input.copyTo(output, overwrite = true)
                return
            }
            ZipOutputStream(output.outputStream().buffered()).use { out ->
                for (entry in zip.entries()) {
                    if (shouldRemove(entry)) continue
                    out.putNextEntry(ZipEntry(entry.name).apply { time = entry.time })
                    if (!entry.isDirectory)
                        zip.getInputStream(entry).use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
        }
    }

    private fun shouldRemove(entry: ZipEntry): Boolean =
        REMOVE_PREFIXES.any { entry.name.startsWith(it) } ||
        REMOVE_CLASSES.any { entry.name == "$it.class" || entry.name.startsWith("$it$") }

    companion object {
        private const val MODEL = "net/fortuna/ical4j/model"

        /** Groovy runtime/extension classes and resources */
        private val REMOVE_PREFIXES = listOf(
            "groovy/",
            "META-INF/groovy/",
            "net/fortuna/ical4j/groovy/"
        )

        /**
         * Classes written in Groovy that extend/implement Groovy types (`groovy.util.Factory` etc.), used
         * for ical4j's Groovy `ContentBuilder`. As the Groovy runtime is not on our classpath, these classes
         * can't be loaded anyway.
         */
        private val REMOVE_CLASSES = listOf(
            "$MODEL/CalendarFactory",
            "$MODEL/ComponentFactoryWrapper",
            "$MODEL/ContentBuilder",
            "$MODEL/ParameterFactoryWrapper",
            "$MODEL/ParameterListFactory",
            "$MODEL/PropertyFactoryWrapper",
            "$MODEL/component/XComponentFactory",
            "$MODEL/parameter/XParameterFactory",
            "$MODEL/property/AbstractPropertyFactory",
            "$MODEL/property/DefaultPropertyFactory",
            "$MODEL/property/XPropertyFactory"
        )
    }
}
