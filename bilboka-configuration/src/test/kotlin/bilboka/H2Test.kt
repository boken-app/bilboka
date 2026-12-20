package bilboka

import bilboka.core.book.domain.BookEntries
import bilboka.core.book.domain.MaintenanceItems
import bilboka.core.user.domain.RegistrationKeys
import bilboka.core.user.domain.UserRegistrations
import bilboka.core.user.domain.Users
import bilboka.core.vehicle.domain.Vehicles
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class H2Test {
    @BeforeAll
    fun setupDatabase() {
        val db = Database.connect("jdbc:h2:mem:test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")
        // The Spring context also connects Exposed to its own DataSource (DatabaseConfig). The tests should use this one.
        TransactionManager.defaultDatabase = db
        transaction(db) {
            SchemaUtils.create(BookEntries, Vehicles, Users, UserRegistrations, RegistrationKeys, MaintenanceItems)
            commit()
        }
    }

    @AfterEach
    fun wipeDatabase() {
        transaction {
            BookEntries.deleteAll()
            Vehicles.deleteAll()
            UserRegistrations.deleteAll()
            RegistrationKeys.deleteAll()
            Users.deleteAll()
            MaintenanceItems.deleteAll()
        }
    }
}
