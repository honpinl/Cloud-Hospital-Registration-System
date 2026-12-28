package com.neusoft.his.dto;

/** 药房核收退药（BR-08 第一阶段）：整张处方退药，必须填写核收原因。 */
public record AcceptReturnCommand(String reason) {
}
