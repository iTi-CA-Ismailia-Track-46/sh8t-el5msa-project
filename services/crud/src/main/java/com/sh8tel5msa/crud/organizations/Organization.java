package com.sh8tel5msa.crud.organizations;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.BaseAuditableEntity;
import com.sh8tel5msa.crud.databases.DatabaseInstance;
import com.sh8tel5msa.crud.users.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "organizations")
@Getter
@Setter
public class Organization extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @OneToMany(
        mappedBy = "organization",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private Set<OrganizationMember> members = new HashSet<>();

    @OneToMany(mappedBy = "organization")
    private Set<App> apps = new HashSet<>();

    @OneToMany(mappedBy = "organization")
    private Set<DatabaseInstance> databases = new HashSet<>();

    public void addMember(OrganizationMember member) {
        member.setOrganization(this);
        members.add(member);
    }

    public void removeMember(OrganizationMember member) {
        members.remove(member);
        member.setOrganization(null);
    }
}
