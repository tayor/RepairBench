package app.repairbench.android.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY full_name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY full_name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE full_name LIKE '%' || :query || '%' OR phone_primary LIKE '%' || :query || '%' ORDER BY full_name COLLATE NOCASE ASC LIMIT 20")
    suspend fun searchByNameOrPhone(query: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(customers: List<CustomerEntity>)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("DELETE FROM customers")
    suspend fun deleteAll()
}

@Dao
interface TicketDao {
    @Query("SELECT * FROM repair_tickets ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<RepairTicketEntity>>

    @Query("SELECT * FROM repair_tickets ORDER BY created_at DESC")
    suspend fun getAll(): List<RepairTicketEntity>

    @Query("SELECT * FROM repair_tickets WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RepairTicketEntity?>

    @Query("SELECT * FROM repair_tickets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RepairTicketEntity?

    @Query("SELECT * FROM repair_tickets WHERE ticket_number = :ticketNumber LIMIT 1")
    suspend fun getByTicketNumber(ticketNumber: String): RepairTicketEntity?

    @Query("SELECT * FROM repair_tickets WHERE id LIKE :idPrefix || '%' LIMIT 1")
    suspend fun getByIdPrefix(idPrefix: String): RepairTicketEntity?

    @Query("SELECT * FROM repair_tickets WHERE customer_id = :customerId ORDER BY created_at DESC")
    fun observeByCustomer(customerId: String): Flow<List<RepairTicketEntity>>

    @Query("SELECT * FROM repair_tickets WHERE customer_id = :customerId ORDER BY created_at DESC")
    suspend fun getByCustomer(customerId: String): List<RepairTicketEntity>

    @Query("SELECT DISTINCT device_brand FROM repair_tickets WHERE device_brand IS NOT NULL AND device_brand != '' ORDER BY device_brand COLLATE NOCASE ASC")
    fun observeDistinctBrands(): Flow<List<String>>

    @Query("SELECT DISTINCT device_model FROM repair_tickets WHERE device_model != '' ORDER BY device_model COLLATE NOCASE ASC")
    fun observeDistinctModels(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ticket: RepairTicketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tickets: List<RepairTicketEntity>)

    @Update
    suspend fun update(ticket: RepairTicketEntity)

    @Query("DELETE FROM repair_tickets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM repair_tickets")
    suspend fun deleteAll()
}

@Dao
interface TicketFtsDao {
    @Query("SELECT ticket_id FROM tickets_fts WHERE tickets_fts MATCH :ftsQuery")
    suspend fun searchTicketIds(ftsQuery: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TicketFtsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TicketFtsEntity>)

    @Query("DELETE FROM tickets_fts WHERE ticket_id = :ticketId")
    suspend fun deleteByTicketId(ticketId: String)

    @Query("DELETE FROM tickets_fts")
    suspend fun deleteAll()
}

@Dao
interface LineItemDao {
    @Query("SELECT * FROM line_items ORDER BY sort_order ASC")
    fun observeAll(): Flow<List<LineItemEntity>>

    @Query("SELECT * FROM line_items ORDER BY sort_order ASC")
    suspend fun getAll(): List<LineItemEntity>

    @Query("SELECT * FROM line_items WHERE ticket_id = :ticketId ORDER BY sort_order ASC")
    fun observeForTicket(ticketId: String): Flow<List<LineItemEntity>>

    @Query("SELECT * FROM line_items WHERE ticket_id = :ticketId ORDER BY sort_order ASC")
    suspend fun getForTicket(ticketId: String): List<LineItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LineItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LineItemEntity>)

    @Query("DELETE FROM line_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM line_items")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paid_at DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paid_at DESC")
    suspend fun getAll(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE ticket_id = :ticketId ORDER BY paid_at DESC")
    fun observeForTicket(ticketId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE ticket_id = :ticketId ORDER BY paid_at DESC")
    suspend fun getForTicket(ticketId: String): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface TicketPhotoDao {
    @Query("SELECT * FROM ticket_photos ORDER BY taken_at DESC")
    fun observeAll(): Flow<List<TicketPhotoEntity>>

    @Query("SELECT * FROM ticket_photos ORDER BY taken_at ASC")
    suspend fun getAll(): List<TicketPhotoEntity>

    @Query("SELECT * FROM ticket_photos WHERE ticket_id = :ticketId ORDER BY taken_at ASC")
    fun observeForTicket(ticketId: String): Flow<List<TicketPhotoEntity>>

    @Query("SELECT * FROM ticket_photos WHERE ticket_id = :ticketId ORDER BY taken_at ASC")
    suspend fun getForTicket(ticketId: String): List<TicketPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(photo: TicketPhotoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(photos: List<TicketPhotoEntity>)

    @Query("DELETE FROM ticket_photos WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM ticket_photos")
    suspend fun deleteAll()
}

@Dao
interface TicketEventDao {
    @Query("SELECT * FROM ticket_events ORDER BY created_at DESC")
    suspend fun getAll(): List<TicketEventEntity>

    @Query("SELECT * FROM ticket_events WHERE ticket_id = :ticketId ORDER BY created_at DESC")
    fun observeForTicket(ticketId: String): Flow<List<TicketEventEntity>>

    @Query("SELECT * FROM ticket_events WHERE ticket_id = :ticketId ORDER BY created_at DESC")
    suspend fun getForTicket(ticketId: String): List<TicketEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: TicketEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<TicketEventEntity>)

    @Query("DELETE FROM ticket_events")
    suspend fun deleteAll()
}

@Dao
interface ShopProfileDao {
    @Query("SELECT * FROM shop_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<ShopProfileEntity?>

    @Query("SELECT * FROM shop_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): ShopProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ShopProfileEntity)

    @Query("UPDATE shop_profile SET next_ticket_number = :nextNumber WHERE id = 1")
    suspend fun updateNextTicketNumber(nextNumber: Int)
}

@Dao
interface CatalogItemDao {
    @Query("SELECT * FROM catalog_items ORDER BY item_type ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items ORDER BY item_type ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CatalogItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CatalogItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CatalogItemEntity>)

    @Query("DELETE FROM catalog_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM catalog_items")
    suspend fun deleteAll()
}

@Dao
interface MessageTemplateDao {
    @Query("SELECT * FROM message_templates ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM message_templates ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<MessageTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: MessageTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<MessageTemplateEntity>)

    @Query("DELETE FROM message_templates WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM message_templates")
    suspend fun deleteAll()
}
