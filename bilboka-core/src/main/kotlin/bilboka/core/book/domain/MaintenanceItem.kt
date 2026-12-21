package bilboka.core.book.domain

import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.dao.IntEntity
import org.jetbrains.exposed.v1.dao.IntEntityClass

object MaintenanceItems : IntIdTable() {
    val item = varchar("item", 100).uniqueIndex()

    fun getItem(item: String): MaintenanceItem? {
        return MaintenanceItem.find { MaintenanceItems.item eq item.normalizeAsMaintenanceItem() }.singleOrNull()
    }
}

class MaintenanceItem(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<MaintenanceItem>(MaintenanceItems)

    var item by MaintenanceItems.item.transform(
        unwrap = { a: String -> a.normalizeAsMaintenanceItem() },
        wrap = { a: String -> a }
    )

}

fun String.normalizeAsMaintenanceItem(): String {
    return this.trim().replace(' ', '_')
        .replace('æ', 'e', true)
        .replace('ø', 'o', true)
        .replace('å', 'a', true)
        .uppercase()
}
