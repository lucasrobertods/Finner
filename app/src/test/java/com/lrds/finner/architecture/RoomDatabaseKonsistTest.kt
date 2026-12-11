package com.lrds.finner.architecture

import com.lemonappdev.konsist.api.ext.list.withAnnotationNamed
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomDatabaseKonsistTest {

    @Test
    fun `Room Entity classes reside in core database entity package with Entity suffix`() {
        val entities = KonsistScopes.finnerClasses.withAnnotationNamed("Entity")
        assertTrue("Expected at least one Room @Entity class", entities.isNotEmpty())

        entities.assertTrue(
            additionalMessage = "All Room @Entity classes must be data classes residing in " +
                "com.lrds.finner.core.database.entity.. and end with 'Entity'.",
        ) { entity ->
            entity.resideInPackage("com.lrds.finner.core.database.entity..") &&
                entity.name.endsWith("Entity") &&
                entity.hasDataModifier
        }
    }

    @Test
    fun `Room Dao interfaces reside in core database dao package with Dao suffix`() {
        val daos = KonsistScopes.finnerInterfaces.withAnnotationNamed("Dao")
        assertTrue("Expected at least one Room @Dao interface", daos.isNotEmpty())

        daos.assertTrue(
            additionalMessage = "All Room @Dao interfaces must reside in com.lrds.finner.core.database.dao.. " +
                "and end with 'Dao'.",
        ) { dao ->
            dao.resideInPackage("com.lrds.finner.core.database.dao..") &&
                dao.name.endsWith("Dao")
        }
    }

    @Test
    fun `Room Database classes reside in core database package with Database suffix`() {
        val databases = KonsistScopes.finnerClasses.withAnnotationNamed("Database")
        assertTrue("Expected at least one Room @Database class", databases.isNotEmpty())

        databases.assertTrue(
            additionalMessage = "All Room @Database classes must reside in com.lrds.finner.core.database.. " +
                "and end with 'Database'.",
        ) { db ->
            db.resideInPackage("com.lrds.finner.core.database..") &&
                db.name.endsWith("Database")
        }
    }
}
