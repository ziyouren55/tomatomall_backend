package com.example.tomatomall.po;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;

@Getter
@Setter
@NoArgsConstructor
@Entity
public class Cart
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cart_item_id",
        columnDefinition = "INT COMMENT '购物车商品id'")
    private Integer cartItemId;

    @Column(name = "user_id", nullable = false,
        columnDefinition = "INT COMMENT '用户id，关联用户表'")
    private Integer userId;

    @Column(name = "product_id",nullable = false,
        columnDefinition = "INT COMMENT '商品id，关联商品表'")
    private Integer productId;

    @Column(name = "quantity", nullable = false,
        columnDefinition = "INT DEFAULT 1 COMMENT '商品数量，默认为1'")
    private Integer quantity = 1;

    @Column(name = "state", nullable = false,
        columnDefinition = "VARCHAR(20) DEFAULT 'SHOW' COMMENT '购物车项状态：SHOW-显示，HIDE-隐藏'")
    private String state = "SHOW";

}
