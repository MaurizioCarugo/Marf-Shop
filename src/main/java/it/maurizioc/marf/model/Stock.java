// Dichiara il package in cui si trova questa classe, allineato alla struttura del progetto
package it.maurizioc.marf.model;

// Importa le annotazioni JPA (Jakarta Persistence) per mappare la classe su una tabella del database
import jakarta.persistence.*;
// Importa Lombok per generare automaticamente costruttore vuoto, getter e setter in compilazione
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
// Importa Instant per rappresentare un istante temporale preciso (utile per i timestamp)
import java.time.Instant;

// Indica a Hibernate/JPA che questa classe Java rappresenta un'entità (una tabella nel DB)
@Entity
// Specifica il nome esatto della tabella nel database MySQL
@Table(name = "stock")
// Genera automaticamente tutti i metodi getter (getId, getStatus, ecc.)
@Getter
// Genera automaticamente tutti i metodi setter (setId, setStatus, ecc.)
@Setter
// Genera un costruttore senza argomenti, obbligatorio per JPA/Hibernate
@NoArgsConstructor
// Dichiara la classe pubblica Stock
public class Stock {

    // Indica che questo campo è la chiave primaria (Primary Key) della tabella
    @Id
    // Delega al database (MySQL AUTO_INCREMENT) la generazione automatica del valore dell'ID
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    // Campo identificativo univoco di ogni riga della tabella stock
    private Long id;

    // Definisce una relazione molti-a-uno: più righe di stock possono appartenere a un solo Product
    // fetch = FetchType.LAZY carica il Product solo quando viene effettivamente letto (evita query inutili)
    // optional = false indica che il collegamento a un Product è obbligatorio a livello di entità
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    // Specifica la colonna di chiave esterna (Foreign Key) nella tabella stock e la rende non nulla
    @JoinColumn(name = "product_id", nullable = false)
    // Riferimento all'entità Product a cui appartiene questo pezzo o slot
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id")
    private OrderItem orderItem;

    // Configura la colonna "status" come obbligatoria (NOT NULL) nel database
    @Column(nullable = false)
    // Stato dell'unità/slot (es. available, commissioned, sold, removed) con valore predefinito "available"
    private String status = "available";

    // Mappa il campo su "date_added", rendendolo non nullabile e non aggiornabile dopo la creazione
    @Column(name = "date_added", nullable = false, updatable = false)
    // Registra l'istante in cui la riga viene creata in memoria
    private Instant dateAdded = Instant.now();
}