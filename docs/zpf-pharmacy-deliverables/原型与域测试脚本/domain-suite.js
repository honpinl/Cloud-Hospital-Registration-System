/* 张鹏飞 · 药房药库域 / 医技申请 / 权限 / 事务 自动化用例（55 条）
   在浏览器页面上下文执行，全部通过 window.HIS.ops 调用业务服务，不直接改状态。 */
window.__runDomainSuite = function () {
  const H = window.HIS;
  const out = [];
  const reset = () => { H.resetDemo(); return H.getDb(); };
  const rec = (id, title, fn) => {
    reset();
    try {
      const r = fn(H.getDb());
      out.push({ id, title, ok: !!(r && r.ok), detail: (r && r.detail) || '' });
    } catch (e) { out.push({ id, title, ok: false, detail: '异常：' + (e && e.message || e) }); }
  };
  const deny = (fn, kw) => {
    const before = JSON.stringify(H.getDb());
    let e = null; try { fn(); } catch (x) { e = x; }
    const after = JSON.stringify(H.getDb());
    if (!e) return { ok: false, detail: '预期拒绝但操作成功' };
    const m = String(e.message || e);
    if (kw && !m.includes(kw)) return { ok: false, detail: '拒绝原因不符：' + m };
    if (before !== after) return { ok: false, detail: '拒绝后产生数据副作用' };
    return { ok: true, detail: '已拒绝且零副作用：' + m };
  };
  const ok = (cond, msg) => ({ ok: !!cond, detail: msg || '' });
  const flow = (db, id) => db.stockFlows.find(f => f.id === id);

  /* ============ A. 药房发药 FR-32 / BR-04（13 条） ============ */
  rec('PHA-D-01', '未缴费处方不得发药（WAIT_PAY）', db => deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-unpaid'), '待发药'));
  rec('PHA-D-02', '已作废处方不得发药', db => {
    H.ops.opVoidPrescription('staff-doctor', 'rx-unpaid');
    return deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-unpaid'), '待发药');
  });
  rec('PHA-D-03', '已发药处方不得重复发药', db => deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-dispensed'), '已发药'));
  rec('PHA-D-04', '非药房角色调用发药被拒（收费员/医生/ROOT/检验医生）', db => {
    const r = [
      deny(() => H.ops.opDispensePrescription('staff-cashier', 'rx-vc'), '无权'),
      deny(() => H.ops.opDispensePrescription('staff-doctor', 'rx-vc'), '无权'),
      deny(() => H.ops.opDispensePrescription('staff-root', 'rx-vc'), '无权'),
      deny(() => H.ops.opDispensePrescription('staff-lab', 'rx-vc'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '4 类非药房角色全部被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-D-05', '停用账号不得发药', db => {
    H.ops.opToggleStaff('staff-root', 'staff-pharm');
    return deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-vc'), '停用');
  });
  rec('PHA-D-06', '已缴费待发药处方发药成功且状态迁移 WAIT_DISPENSE→DISPENSED', db => {
    const rec0 = H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const rx = db.prescriptions.find(x => x.id === 'rx-vc');
    return ok(rx.status === 'DISPENSED' && rx.dispenseRecordId === rec0.id && rx.dispensedAt, `处方状态 ${rx.status}，发药记录 ${rec0.dispenseNo}`);
  });
  rec('PHA-D-07', '发药生成唯一发药记录（编号/发药人/时间）', db => {
    const before = db.dispenseRecords.length;
    const r = H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const same = db.dispenseRecords.filter(x => x.prescriptionId === 'rx-vc');
    return ok(db.dispenseRecords.length === before + 1 && same.length === 1 && /^DSP-\d{8}-\d{4}$/.test(r.dispenseNo) && r.pharmacistId === 'staff-pharm' && r.dispensedAt, `新增 1 条 ${r.dispenseNo}，操作人 ${r.pharmacistId}`);
  });
  rec('PHA-D-08', '发药按处方明细扣减库存且数量正确', db => {
    const before = db.drugs.find(d => d.id === 'drug-vc').stockQuantity;
    H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const after = db.drugs.find(d => d.id === 'drug-vc').stockQuantity;
    return ok(before === 42 && after === 41, `维生素C片库存 ${before} → ${after}（处方数量 1）`);
  });
  rec('PHA-D-09', '发药写出库流水（DISPENSE_OUT）且前后数量连续', db => {
    const before = db.stockFlows.length;
    const r = H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const f = db.stockFlows[db.stockFlows.length - 1];
    return ok(db.stockFlows.length === before + 1 && f.flowType === 'DISPENSE_OUT' && f.quantityChange === -1 && f.beforeQuantity === 42 && f.afterQuantity === 41 && f.businessType === 'DISPENSE_RECORD' && f.businessId === r.id && f.operatorId === 'staff-pharm', `流水 ${f.id}：42 → 41，关联 ${f.businessId}`);
  });
  rec('PHA-D-10', '库存不足整单拒绝发药且零副作用（2 < 3）', db => deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-lowstock'), '库存不足'));
  rec('PHA-D-11', '多明细部分缺货整单拒绝，不部分发药、不扣其他药品库存', db => {
    const rx = db.prescriptions.find(x => x.id === 'rx-vc');
    rx.items.push({ drugId: 'drug-cef', drugNameSnapshot: '头孢克肟分散片（演示）', specSnapshot: '0.1g×8片', unitPriceSnapshot: 32.5, quantity: 3, usageMethod: '口服', dosage: '每次1片', frequency: '每日2次', days: 3, amount: 97.5 });
    const r = deny(() => H.ops.opDispensePrescription('staff-pharm', 'rx-vc'), '库存不足');
    const vc = db.drugs.find(d => d.id === 'drug-vc').stockQuantity;
    const cef = db.drugs.find(d => d.id === 'drug-cef').stockQuantity;
    return ok(r.ok && vc === 42 && cef === 2 && rx.status === 'WAIT_DISPENSE', `维生素C片仍 42、头孢克肟仍 2、处方仍待发药；${r.detail}`);
  });
  rec('PHA-D-12', '发药写入业务审计日志与患者通知', db => {
    const logs = db.logs.length, nts = db.notifications.length;
    H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const log = db.logs[db.logs.length - 1];
    return ok(db.logs.length === logs + 1 && log.action === '发药' && log.objectType === 'PRESCRIPTION' && log.fromStatus === 'WAIT_DISPENSE' && log.toStatus === 'DISPENSED' && db.notifications.length === nts + 1 && db.notifications[db.notifications.length - 1].template === '发药完成', `日志「${log.action}」+ 通知「${db.notifications[db.notifications.length - 1].template}」`);
  });
  rec('PHA-D-13', '发药不改变收费单金额与状态（药房不收费）', db => {
    const st0 = JSON.stringify(db.settlements.find(s => s.id === 'set-rx-vc'));
    H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const st = db.settlements.find(s => s.id === 'set-rx-vc');
    return ok(JSON.stringify(st) === st0 && st.status === 'PAID' && st.paidAmount === 6.8, '收费单保持 PAID / ¥6.80，字段完全未变');
  });

  /* ============ B. 退药核收 BR-08 两阶段（13 条） ============ */
  rec('PHA-R-01', '未发药处方不得核收退药', db => deny(() => H.ops.opAcceptDrugReturn('staff-pharm', 'rx-vc', '测试'), '只有已发药'));
  rec('PHA-R-02', '非药房角色调用退药核收被拒（收费员/医生/ROOT）', db => {
    const r = [
      deny(() => H.ops.opAcceptDrugReturn('staff-cashier', 'rx-dispensed', '测试'), '无权'),
      deny(() => H.ops.opAcceptDrugReturn('staff-doctor', 'rx-dispensed', '测试'), '无权'),
      deny(() => H.ops.opAcceptDrugReturn('staff-root', 'rx-dispensed', '测试'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '3 类角色全部被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-R-03', '核收退药成功生成待退费退药单（含明细快照）', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '患者退回整张处方药品');
    return ok(ro.status === 'WAIT_REFUND' && /^RT-\d{8}-\d{4}$/.test(ro.returnNo) && ro.pharmacistId === 'staff-pharm' && ro.items.length === 1 && ro.items[0].drugId === 'drug-ibu' && ro.items[0].quantity === 1 && ro.dispenseRecordId === 'disp-001' && ro.settlementId === 'set-rx-dispensed', `退药单 ${ro.returnNo} 状态 ${ro.status}，关联原发药 disp-001`);
  });
  rec('PHA-R-04', '核收回补库存并写 RETURN_IN 流水（86 → 87）', db => {
    const before = db.drugs.find(d => d.id === 'drug-ibu').stockQuantity;
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '回补测试');
    const f = db.stockFlows[db.stockFlows.length - 1];
    const after = db.drugs.find(d => d.id === 'drug-ibu').stockQuantity;
    return ok(before === 86 && after === 87 && f.flowType === 'RETURN_IN' && f.quantityChange === 1 && f.beforeQuantity === 86 && f.afterQuantity === 87 && f.businessId === ro.id, `布洛芬库存 86 → 87，流水 ${f.id} 关联 ${f.businessId}`);
  });
  rec('PHA-R-05', '核收后处方仍 DISPENSED、收费单仍 PAID（两阶段隔离）', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '阶段隔离测试');
    const rx = db.prescriptions.find(x => x.id === 'rx-dispensed');
    const st = db.settlements.find(x => x.id === 'set-rx-dispensed');
    return ok(rx.status === 'DISPENSED' && st.status === 'PAID' && ro.status === 'WAIT_REFUND', `核收后：处方 ${rx.status}、收费单 ${st.status}、退药单 ${ro.status}（退款未发生）`);
  });
  rec('PHA-R-06', '同一处方不能重复核收（已有待退费退药单）', db => {
    H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '首次核收');
    return deny(() => H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '再次核收'), '待退费退药单');
  });
  rec('PHA-R-07', '退药核收原因必填', db => deny(() => H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '   '), '原因'));
  rec('PHA-R-08', '药房管理员不得执行退药退费（职责分离）', db => {
    H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '核收');
    const ro = db.returnOrders[db.returnOrders.length - 1];
    return deny(() => H.ops.opCompleteReturnRefund('staff-pharm', ro.id, '自检'), '无权');
  });
  rec('PHA-R-09', '收费员完成退药退费，三单联动一致', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '核收');
    const done = H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '凭退药单退费');
    const rx = db.prescriptions.find(x => x.id === 'rx-dispensed');
    const st = db.settlements.find(x => x.id === 'set-rx-dispensed');
    return ok(done.status === 'COMPLETED' && rx.status === 'RETURNED' && st.status === 'REFUNDED' && st.refundedAmount === 22.8 && done.refundedBy === 'staff-cashier', `退药单 ${done.status} / 处方 ${rx.status} / 收费单 ${st.status} 退 ${st.refundedAmount}`);
  });
  rec('PHA-R-10', '退药退费阶段库存不再变化（不重复回补）', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '核收');
    const s1 = db.drugs.find(d => d.id === 'drug-ibu').stockQuantity, f1 = db.stockFlows.length;
    H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '退费');
    const s2 = db.drugs.find(d => d.id === 'drug-ibu').stockQuantity, f2 = db.stockFlows.length;
    return ok(s1 === 87 && s2 === 87 && f1 === f2, `退费前后库存均 87、流水条数均 ${f1}`);
  });
  rec('PHA-R-11', '同一退药单不能重复退费', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '核收');
    H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '首次退费');
    return deny(() => H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '再次退费'), '已完成退费');
  });
  rec('PHA-R-12', '已退药处方不能再次核收退药', db => {
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '核收');
    H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '退费');
    return deny(() => H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '再核收'), '只有已发药');
  });
  rec('PHA-R-13', '已发药处方不能由收费员直接退费（必须先药房核收）', db => deny(() => H.ops.opDirectRefund('staff-cashier', 'set-rx-dispensed', '直接退', false), '药房核验'));

  /* ============ C. 库存管理 FR-33（9 条） ============ */
  rec('PHA-S-01', '入库增加库存并写 INBOUND 流水', db => {
    const f = H.ops.opInboundStock('staff-pharm', 'drug-cef', 10, '模拟采购入库');
    const dr = db.drugs.find(d => d.id === 'drug-cef');
    return ok(dr.stockQuantity === 12 && f.flowType === 'INBOUND' && f.quantityChange === 10 && f.beforeQuantity === 2 && f.afterQuantity === 12 && f.operatorId === 'staff-pharm', `头孢克肟 2 → 12，流水 ${f.id}`);
  });
  rec('PHA-S-02', '入库数量必须为正整数（0 / -1 / 1.5 均拒绝）', db => {
    const r = [deny(() => H.ops.opInboundStock('staff-pharm', 'drug-cef', 0, 'x'), '正整数'), deny(() => H.ops.opInboundStock('staff-pharm', 'drug-cef', -1, 'x'), '正整数'), deny(() => H.ops.opInboundStock('staff-pharm', 'drug-cef', 1.5, 'x'), '正整数')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '3 种非法数量全部拒绝且零副作用' : JSON.stringify(r));
  });
  rec('PHA-S-03', '入库原因必填', db => deny(() => H.ops.opInboundStock('staff-pharm', 'drug-cef', 5, '  '), '原因'));
  rec('PHA-S-04', '非药房角色不得入库（收费员/ROOT/医生）', db => {
    const r = [deny(() => H.ops.opInboundStock('staff-cashier', 'drug-cef', 5, 'x'), '无权'), deny(() => H.ops.opInboundStock('staff-root', 'drug-cef', 5, 'x'), '无权'), deny(() => H.ops.opInboundStock('staff-doctor', 'drug-cef', 5, 'x'), '无权')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '3 类角色全部被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-S-05', '库存调增/调减正确并写 ADJUST 流水', db => {
    const f1 = H.ops.opAdjustStock('staff-pharm', 'drug-vc', 5, '模拟盘盈');
    const f2 = H.ops.opAdjustStock('staff-pharm', 'drug-vc', -2, '模拟破损');
    const dr = db.drugs.find(d => d.id === 'drug-vc');
    return ok(dr.stockQuantity === 45 && f1.flowType === 'ADJUST_INCREASE' && f1.beforeQuantity === 42 && f1.afterQuantity === 47 && f2.flowType === 'ADJUST_DECREASE' && f2.beforeQuantity === 47 && f2.afterQuantity === 45, `42 → 47 → 45，两条 ADJUST 流水齐全`);
  });
  rec('PHA-S-06', '盘亏超额整笔拒绝，库存不得为负', db => {
    const r = deny(() => H.ops.opAdjustStock('staff-pharm', 'drug-cef', -3, '盘亏'), '不得为负');
    return ok(r.ok && db.drugs.find(d => d.id === 'drug-cef').stockQuantity === 2, `头孢克肟保持 2；${r.detail}`);
  });
  rec('PHA-S-07', '调整原因为空或数量为 0 均被拒', db => {
    const r = [deny(() => H.ops.opAdjustStock('staff-pharm', 'drug-vc', 1, ''), '原因'), deny(() => H.ops.opAdjustStock('staff-pharm', 'drug-vc', 0, '零调整'), '非零整数')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '原因必填 + 非零整数均拦截' : JSON.stringify(r));
  });
  rec('PHA-S-08', '非药房角色不得调整库存（收费员/ROOT）', db => {
    const r = [deny(() => H.ops.opAdjustStock('staff-cashier', 'drug-vc', -1, 'x'), '无权'), deny(() => H.ops.opAdjustStock('staff-root', 'drug-vc', -1, 'x'), '无权')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '收费员与 ROOT 均被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-S-09', '库存流水只追加，before/after 与当前库存连续一致', db => {
    H.ops.opInboundStock('staff-pharm', 'drug-cef', 10, '入库');
    H.ops.opDispensePrescription('staff-pharm', 'rx-lowstock');
    H.ops.opAcceptDrugReturn('staff-pharm', 'rx-lowstock', '退回');
    H.ops.opAdjustStock('staff-pharm', 'drug-cef', -1, '模拟破损');
    const chain = db.stockFlows.filter(f => f.drugId === 'drug-cef').sort((a, b) => new Date(a.occurredAt) - new Date(b.occurredAt));
    let prev = 2, bad = '';
    for (const f of chain) { if (f.beforeQuantity !== prev || f.afterQuantity !== prev + f.quantityChange) { bad = f.id + ' 断链'; break; } prev = f.afterQuantity; }
    const cur = db.drugs.find(d => d.id === 'drug-cef').stockQuantity;
    return ok(!bad && prev === cur, bad || `头孢克肟流水链 2 → 12 → 9 → 12 → 11，与当前库存 ${cur} 一致（${chain.length} 条）`);
  });

  /* ============ D. 权限与职责分离 NFR-02/08（8 条） ============ */
  rec('PHA-P-01', '药房管理员不得收费', db => deny(() => H.ops.opPaySettlement('staff-pharm', 'set-rx-unpaid', { method: 'CASH' }), '无权'));
  rec('PHA-P-02', '药房管理员不得开立或作废处方', db => {
    const r = [
      deny(() => H.ops.opCreatePrescription('staff-pharm', 'reg-007', { drugId: 'drug-vc', quantity: 1, method: 'CASH', usageMethod: '口服', dosage: '1片', frequency: '每日3次', days: 3 }), '无权'),
      deny(() => H.ops.opVoidPrescription('staff-pharm', 'rx-unpaid'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '开立/作废处方均被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-P-03', '药房管理员不得直接办理退费', db => deny(() => H.ops.opDirectRefund('staff-pharm', 'set-rx-vc', '越权退费', false), '无权'));
  rec('PHA-P-04', '药房管理员不得开立或作废医技申请', db => {
    const r = [
      deny(() => H.ops.opCreateTechOrder('staff-pharm', 'reg-007', 'LAB', ['ti-cbc'], 'CASH'), '无权'),
      deny(() => H.ops.opVoidTechOrder('staff-pharm', 'to-check-us-unpaid'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '开立/作废医技申请均被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-P-05', '收费员不得发药或核收退药', db => {
    const r = [deny(() => H.ops.opDispensePrescription('staff-cashier', 'rx-vc'), '无权'), deny(() => H.ops.opAcceptDrugReturn('staff-cashier', 'rx-dispensed', 'x'), '无权')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '发药/核收均被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-P-06', '医生与 ROOT 不得入库、调整库存或核收退药', db => {
    const r = [
      deny(() => H.ops.opInboundStock('staff-doctor', 'drug-vc', 1, 'x'), '无权'),
      deny(() => H.ops.opAdjustStock('staff-root', 'drug-vc', -1, 'x'), '无权'),
      deny(() => H.ops.opAcceptDrugReturn('staff-root', 'rx-dispensed', 'x'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '3 项越权全部被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-P-07', '药房不得启停账号；AP-01 未授权时目录只读', db => {
    const r = [
      deny(() => H.ops.opToggleStaff('staff-pharm', 'staff-lab'), '无权'),
      deny(() => H.ops.opDrugCatalogWrite('staff-pharm', 'create', { code: 'D-NEW', nameZh: '测试药', nameEn: 'Test', spec: '1g', unit: '盒', price: 1 }), 'AP-01'),
      deny(() => H.ops.opDrugCatalogWrite('staff-root', 'create', { code: 'D-NEW', nameZh: '测试药', nameEn: 'Test', spec: '1g', unit: '盒', price: 1 }), 'AP-01')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '药房启停账号被拒；AP-01=PENDING 时 ROOT 与药房均不可写目录' : JSON.stringify(r));
  });
  rec('PHA-P-08', 'ROOT 不得办理任何业务（发药/核收/收费/退费/入库）', db => {
    const r = [
      deny(() => H.ops.opDispensePrescription('staff-root', 'rx-vc'), '无权'),
      deny(() => H.ops.opAcceptDrugReturn('staff-root', 'rx-dispensed', 'x'), '无权'),
      deny(() => H.ops.opPaySettlement('staff-root', 'set-rx-unpaid', { method: 'CASH' }), '无权'),
      deny(() => H.ops.opDirectRefund('staff-root', 'set-rx-vc', 'x', false), '无权'),
      deny(() => H.ops.opInboundStock('staff-root', 'drug-vc', 1, 'x'), '无权')
    ];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '5 项 ROOT 业务越权全部被拒且零副作用' : JSON.stringify(r));
  });

  /* ============ E. 医技/处方开立与作废 FR-30（8 条） ============ */
  rec('PHA-C-01', '医生开立医技申请成功：待缴费 + 待收费单 + 支付方式快照', db => {
    const o = H.ops.opCreateTechOrder('staff-doctor', 'reg-007', 'LAB', ['ti-cbc'], 'ONLINE');
    const st = db.settlements.find(s => s.sourceType === 'TECH_ORDER' && s.sourceId === o.id);
    return ok(o.status === 'WAIT_PAY' && o.totalAmount === 25 && o.selectedMethod === 'ONLINE' && o.executingDepartmentId === 'dept-lab' && st && st.status === 'WAIT_PAY' && st.selectedMethod === 'ONLINE' && st.receivableAmount === 25, `申请 ${o.orderNo} 待缴 ¥25.00，待收费单 ${st && st.settlementNo}`);
  });
  rec('PHA-C-02', '未缴费医技申请作废成功，待收费单同步取消', db => {
    const o = H.ops.opCreateTechOrder('staff-doctor', 'reg-007', 'LAB', ['ti-cbc'], 'CASH');
    const st = db.settlements.find(s => s.sourceType === 'TECH_ORDER' && s.sourceId === o.id);
    const v = H.ops.opVoidTechOrder('staff-doctor', o.id);
    return ok(v.status === 'VOIDED' && st.status === 'CANCELLED' && v.voidedBy === 'staff-doctor', `申请 ${v.orderNo} VOIDED，待收费单 ${st.settlementNo} CANCELLED`);
  });
  rec('PHA-C-03', '已缴费医技申请不能作废', db => deny(() => H.ops.opVoidTechOrder('staff-doctor', 'to-check-ct'), '仅尚未缴费'));
  rec('PHA-C-04', '未接诊/非本人诊次不能开立申请', db => {
    const r = [deny(() => H.ops.opCreateTechOrder('staff-doctor', 'reg-004', 'LAB', ['ti-cbc'], 'CASH'), '只有在就诊中'), deny(() => H.ops.opCreateTechOrder('staff-doctor', 'reg-008', 'LAB', ['ti-cbc'], 'CASH'), '只有在就诊中')];
    return ok(r.every(x => x.ok), r.every(x => x.ok) ? '待诊与已完成诊次均被拒且零副作用' : JSON.stringify(r));
  });
  rec('PHA-C-05', '医生开立处方成功：待缴费 + 待收费单，未缴费不进入药房', db => {
    const rx = H.ops.opCreatePrescription('staff-doctor', 'reg-007', { drugId: 'drug-vc', quantity: 2, usageMethod: '口服', dosage: '每次1片', frequency: '每日3次', days: 5, method: 'INSURANCE' });
    const st = db.settlements.find(s => s.sourceType === 'PRESCRIPTION' && s.sourceId === rx.id);
    return ok(rx.status === 'WAIT_PAY' && rx.totalAmount === 13.6 && rx.selectedMethod === 'INSURANCE' && st && st.status === 'WAIT_PAY' && db.dispenseRecords.every(x => x.prescriptionId !== rx.id), `处方 ${rx.prescriptionNo} 待缴 ¥13.60，未生成发药记录`);
  });
  rec('PHA-C-06', '未缴费处方作废成功，待收费单同步取消', db => {
    const rx = H.ops.opCreatePrescription('staff-doctor', 'reg-007', { drugId: 'drug-vc', quantity: 1, usageMethod: '口服', dosage: '每次1片', frequency: '每日3次', days: 3, method: 'CASH' });
    const st = db.settlements.find(s => s.sourceType === 'PRESCRIPTION' && s.sourceId === rx.id);
    const v = H.ops.opVoidPrescription('staff-doctor', rx.id);
    return ok(v.status === 'VOIDED' && st.status === 'CANCELLED', `处方 ${v.prescriptionNo} VOIDED，待收费单 ${st.settlementNo} CANCELLED`);
  });
  rec('PHA-C-07', '已缴费处方不能作废', db => deny(() => H.ops.opVoidPrescription('staff-doctor', 'rx-vc'), '仅尚未缴费'));
  rec('PHA-C-08', '医技跨类型执行被拒（检查医生处理检验申请）', db => deny(() => H.ops.opStartTechOrder('staff-check', 'to-lab-cbc'), '越权'));

  /* ============ F. 重复提交 / 退号 / 事务一致性（4 条） ============ */
  rec('PHA-T-01', '重复收费被拦截（BR-06，第二次提交 409 语义）', db => deny(() => H.ops.opPaySettlement('staff-cashier', 'set-rx-vc', { method: 'CASH' }), '重复收费'));
  rec('PHA-T-02', '有效退号释放号源 1 个且仅释放一次', db => {
    const sch = db.schedules.find(s => s.id === 'sch-today-am');
    const before = sch.remainingSlots;
    const r = H.ops.opCancelRegistration({ kind: 'public', id: 'pa01' }, 'reg-002');
    const mid = sch.remainingSlots;
    const again = deny(() => H.ops.opCancelRegistration({ kind: 'public', id: 'pa01' }, 'reg-002'), '已退号');
    return ok(r.reg.status === 'CANCELLED' && mid === before + 1 && sch.remainingSlots === mid && again.ok && !r.refunded, `余号 ${before} → ${mid}（仅 +1），重复退号被拒，未缴挂号费无退费`);
  });
  rec('PHA-T-03', '已接诊挂号不能退号（reg-006 就诊中）', db => deny(() => H.ops.opCancelRegistration({ kind: 'staff', id: 'staff-cashier' }, 'reg-006'), '已接诊'));
  rec('PHA-T-04', '数据一致性总检：无负库存 / 流水链连续 / 处方-收费-发药-退药单一致', db => {
    H.ops.opDispensePrescription('staff-pharm', 'rx-vc');
    const ro = H.ops.opAcceptDrugReturn('staff-pharm', 'rx-dispensed', '一致性回归');
    H.ops.opCompleteReturnRefund('staff-cashier', ro.id, '一致性回归');
    H.ops.opInboundStock('staff-pharm', 'drug-cef', 10, '补货');
    const bad = [];
    db.drugs.forEach(d => { if (d.stockQuantity < 0) bad.push('负库存 ' + d.code); });
    db.drugs.forEach(d => {
      const fs = db.stockFlows.filter(f => f.drugId === d.id).sort((a, b) => new Date(a.occurredAt) - new Date(b.occurredAt) || a.id.localeCompare(b.id));
      for (let i = 1; i < fs.length; i++) if (fs[i].beforeQuantity !== fs[i - 1].afterQuantity) bad.push('流水断链 ' + d.code + ' ' + fs[i].id);
      if (fs.length && fs[fs.length - 1].afterQuantity !== d.stockQuantity) bad.push('流水与库存不符 ' + d.code);
    });
    db.prescriptions.forEach(rx => {
      const st = db.settlements.find(s => s.sourceType === 'PRESCRIPTION' && s.sourceId === rx.id);
      if (rx.status === 'DISPENSED' && !db.dispenseRecords.some(d => d.prescriptionId === rx.id)) bad.push('已发药无记录 ' + rx.prescriptionNo);
      if (rx.status === 'DISPENSED' && (!st || st.status !== 'PAID')) bad.push('已发药但收费单非 PAID ' + rx.prescriptionNo);
      if (rx.status === 'RETURNED' && (!st || st.status !== 'REFUNDED')) bad.push('已退药但收费单未退 ' + rx.prescriptionNo);
      if (rx.status === 'WAIT_DISPENSE' && (!st || st.status !== 'PAID')) bad.push('待发药但收费单未缴 ' + rx.prescriptionNo);
    });
    db.returnOrders.forEach(r => { const rx = db.prescriptions.find(x => x.id === r.prescriptionId); if (r.status === 'WAIT_REFUND' && rx.status !== 'DISPENSED') bad.push('待退费退药单对应处方非已发药 ' + r.returnNo); if (r.status === 'COMPLETED' && rx.status !== 'RETURNED') bad.push('已完成退药单对应处方非已退药 ' + r.returnNo); });
    return ok(bad.length === 0, bad.length ? bad.join('；') : `5 种药品库存 ≥ 0，${db.stockFlows.length} 条流水全部连续，处方/收费/发药/退药单状态一致`);
  });

  return { at: new Date().toISOString(), total: out.length, pass: out.filter(r => r.ok).length, rows: out };
};
