package com.enterprise.wms.domain.entity;

import com.enterprise.wms.domain.WmsEnums.InspectionResult;
import com.enterprise.wms.domain.WmsEnums.ReturnDisposition;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "return_order_line")
public class ReturnOrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "return_order_id")
    private ReturnOrder returnOrder;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "return_qty", nullable = false)
    private Integer returnQty;

    @Enumerated(EnumType.STRING)
    @Column(name = "inspection_result")
    private InspectionResult inspectionResult;

    @Enumerated(EnumType.STRING)
    @Column(name = "disposition")
    private ReturnDisposition disposition = ReturnDisposition.PENDING;
}
