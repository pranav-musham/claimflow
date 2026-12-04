package com.claimflow.claim;

import com.claimflow.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name="claims")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name="employee_id")
    private User employee;

    @Setter
    private String title;

    @Setter
    private String description;

    //no setter on purpose: status changes will go through business methods in Sprint 4
    @Enumerated(EnumType.STRING)
    private ClaimStatus status= ClaimStatus.DRAFT;

    private Instant submittedAt;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    //mappedBy= the line item's "claim" field owns the foreign key
    // cascade ALL: saving/deleting a claim saves/deletes its items
    // orphanRemoval: removing an item from this list deletes it from the database
    @OneToMany(mappedBy ="claim" , cascade = CascadeType.ALL, orphanRemoval =true)
    private List<ClaimLineItem> items = new ArrayList<>();

    public Claim( User employee, String title){
        this.employee = employee;
        this.title = title;
    }

    public void addItem(ClaimLineItem item){
        items.add(item);
        item.setClaim(this);
    }

    public void removeItem(ClaimLineItem item){
        items.remove(item);
        item.setClaim(null);
    }

    public List<Object> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getTotal(){
        return items.stream().map(ClaimLineItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
