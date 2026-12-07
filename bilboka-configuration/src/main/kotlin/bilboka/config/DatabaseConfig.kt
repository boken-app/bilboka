package bilboka.config

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.springframework.beans.factory.ObjectProvider
import org.springframework.context.annotation.Configuration
import javax.sql.DataSource

/**
 * Kobler Exposed til samme DataSource (spring.datasource.*) som Flyway migrerer, så det finnes én kilde til
 * databaseoppsettet. På Heroku settes SPRING_DATASOURCE_URL/USERNAME/PASSWORD av buildpacken ut fra DATABASE_URL.
 *
 * Kobler ikke til noe hvis det ikke finnes en DataSource (f.eks. i @WebMvcTest-tester).
 */
@Configuration
class DatabaseConfig(dataSource: ObjectProvider<DataSource>) {

    val database: Database? = dataSource.ifAvailable
        ?.let { Database.connect(it) }
        ?.also { TransactionManager.defaultDatabase = it }
}
