package com.neusoft.his.support;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/** 服务端中英文业务提示。RestBean 字段不变，提示文本按请求语言本地化（NFR-06）。 */
@Component
public class MessageService {

    private static final Map<String, String[]> MESSAGES = new HashMap<>();

    static {
        add("common.success", "操作成功", "Operation succeeded");
        add("common.created", "创建成功", "Created successfully");
        add("generic.badRequest", "请求参数不合法", "Invalid request");
        add("generic.systemError", "系统内部错误，请稍后重试", "Internal error, please try again later");

        add("auth.staff.invalidCredentials", "员工账号或密码错误", "Invalid staff login name or password");
        add("auth.account.disabled", "账号已停用", "Account is disabled");
        add("auth.token.invalid", "登录状态已失效，请重新登录", "Session expired, please sign in again");
        add("auth.staff.required", "请先登录员工账号", "Staff login required");
        add("auth.public.required", "请先登录公众账号", "Public account login required");
        add("auth.forbidden.role", "当前角色无权执行该操作", "Your role is not allowed to perform this action");
        add("auth.public.invalidCredentials", "公众账号或密码错误", "Invalid public account or password");

        add("account.loginName.exists", "该姓名已注册，请直接登录", "This name is already registered; please sign in");
        add("account.loginName.required", "登录名不能为空", "Login name is required");
        add("account.loginName.invalid", "登录名格式无效", "Invalid login name");
        add("account.name.required", "请输入真实姓名", "Real name is required");
        add("account.name.invalid", "姓名须为2-50位中文、字母、数字或 _ . @ · -，不能含空格", "Name must be 2-50 Chinese characters, letters, digits or _ . @ · - without spaces");
        add("account.name.tooLong", "姓名不能超过60个字符", "Name must be at most 60 characters");
        add("account.password.tooShort", "密码长度至少 6 位", "Password must be at least 6 characters");
        add("account.password.tooLong", "密码长度不能超过64位", "Password must be at most 64 characters");
        add("account.phone.required", "请输入手机号", "Mobile number is required");
        add("account.phone.invalid", "手机号格式无效（5-20位数字、+、-或空格）", "Invalid mobile number (5-20 digits, +, - or spaces)");
        add("account.documentNo.required", "请输入身份证号/证件号码", "ID/document number is required");
        add("account.documentNo.invalid", "证件号码格式无效（身份证为15或18位，末位可为X）", "Invalid document number (ID card: 15 or 18 characters, last may be X)");
        add("account.documentNo.exists", "该证件号码已注册，请直接登录或联系窗口", "This document number is already registered; please sign in or contact the desk");
        add("account.gender.required", "请选择性别", "Gender is required");
        add("account.birthDate.invalid", "出生日期格式无效（yyyy-MM-dd且不能晚于今天）", "Invalid birth date (yyyy-MM-dd and not in the future)");
        add("account.email.tooLong", "电子邮箱不能超过100个字符", "Email must be at most 100 characters");
        add("account.notFound", "账号不存在", "Account not found");
        add("account.oldPassword.invalid", "原密码不正确", "Current password is incorrect");
        add("account.password.reset", "密码已重置，请使用新密码登录", "Password has been reset. Please sign in with your new password");

        add("hospital.location.invalid", "定位坐标无效，请重新获取位置", "Invalid location coordinates; please try locating again");
        add("realHospital.notFound", "真实医院参考记录不存在或已停用", "Real hospital reference not found or disabled");

        add("patient.notFound", "患者档案不存在", "Patient not found");
        add("patient.notOwned", "无权访问该就诊人", "You are not allowed to access this patient");
        add("patient.document.exists", "该证件已建档，请直接检索复用", "A patient with this document already exists");
        add("patient.requiredFields", "姓名、证件类型、证件号码不能为空", "Name, document type and document number are required");
        add("patient.documentType.invalid", "证件类型不支持", "Unsupported document type");
        add("patient.gender.invalid", "性别取值不合法", "Invalid gender value");

        add("staff.notFound", "员工账号不存在", "Staff account not found");
        add("staff.loginName.exists", "登录名或工号已存在", "Login name or staff number already exists");
        add("staff.role.notFound", "角色不存在", "Role not found");
        add("staff.department.required", "业务岗位必须绑定所属科室", "A department is required for business roles");
        add("staff.department.notFound", "科室不存在", "Department not found");
        add("staff.disabled", "员工账号已停用", "Staff account disabled");
        add("role.notFound", "角色不存在", "Role not found");
        add("role.menu.invalid", "菜单编码包含未授权项", "Menu codes contain unsupported entries");

        add("schedule.notFound", "排班不存在", "Schedule not found");
        add("schedule.disabled", "该排班已停诊", "This schedule is disabled");
        add("schedule.datePast", "不能预约已过去的日期", "Cannot register for a past date");
        add("schedule.slotsExhausted", "号源已满，请选择其他排班", "No slots left, please choose another schedule");

        add("registration.notFound", "挂号单不存在", "Registration not found");
        add("registration.notOwned", "无权访问该挂号单", "You are not allowed to access this registration");
        add("registration.pay.invalidStatus", "当前状态不能支付挂号费：{0}", "Registration fee cannot be paid in status {0}");
        add("registration.arrive.invalidStatus", "当前状态不能办理到院确认：{0}", "Arrival confirmation is not allowed in status {0}");
        add("registration.arrive.feeRequired", "该预约有挂号费，请先按现场流程缴纳挂号费", "This appointment requires an on-site registration fee payment");
        add("registration.cancel.pendingPay", "已生成挂号费待缴单且尚未缴费的挂号单不能退号", "A registration with an unpaid registration fee cannot be cancelled");
        add("registration.cancel.alreadyCancelled", "该挂号单已退号", "Registration is already cancelled");
        add("registration.cancel.consultedOrCompleted", "已接诊或已完成的挂号单不能退号", "A consulted or completed registration cannot be cancelled");
        add("registration.cancel.windowExpired", "已超过退号时间窗口：仅可在预约日前或挂号成功后 {0} 分钟内退号", "Cancellation window has expired: only before the appointment date or within {0} minutes after registration");
        add("registration.accept.invalidStatus", "当前状态不能接诊：{0}", "Cannot accept registration in status {0}");
        add("registration.accept.notScheduledDoctor", "只能接诊本人排班的患者", "Only the scheduled doctor can accept this patient");
        add("registration.complete.invalidStatus", "当前状态不能结束就诊：{0}", "Cannot complete consultation in status {0}");
        add("registration.complete.notConsultingDoctor", "只能结束本人接诊的就诊", "Only the consulting doctor can complete this consultation");
        add("registration.created.waitPay", "挂号成功，请缴纳挂号费", "Registered successfully, please pay the registration fee");
        add("registration.created.waitConsultation", "挂号成功，已进入待诊", "Registered successfully, waiting for consultation");
        add("registration.created.reserved", "预约成功，已占用号源；到院后现场缴费", "Appointment confirmed; no prepayment, please pay on site");
        add("registration.cancelled", "退号成功", "Registration cancelled");
        add("registration.arrived", "到院确认成功，已进入待诊", "Arrival confirmed, waiting for consultation");

        add("settlement.notFound", "收费单不存在", "Settlement not found");
        add("settlement.notOwned", "无权访问该收费单", "You are not allowed to access this settlement");
        add("settlement.pay.invalidStatus", "收费单当前状态不能收费：{0}", "Settlement cannot be paid in status {0}");
        add("settlement.paymentMethod.required", "请选择支付方式", "Payment method is required");
        add("settlement.paymentMethod.notSelected", "医生尚未询问并选择支付方式，不能收费", "The doctor has not selected a payment method; payment is not allowed");
        add("settlement.paymentMethod.cannotChangeSilently", "收费员不能擅自更改医生已选的支付方式；如需改选须说明原因并经患者确认", "The cashier cannot silently change the doctor-selected payment method; a patient-confirmed reason is required");
        add("settlement.paymentMethod.invalid", "不支持的支付方式", "Unsupported payment method");
        add("settlement.paid", "收费成功", "Payment succeeded");
        add("settlement.refund.alreadyRefunded", "该收费单已退费，不能重复退费", "Settlement has already been refunded");
        add("settlement.refund.notPaid", "收费单尚未收费，不能退费：{0}", "Settlement cannot be refunded in status {0}");
        add("settlement.refund.reasonRequired", "退费必须填写原因", "A refund reason is required");
        add("settlement.refund.registrationViaCancel", "挂号费退费请通过退号办理", "Registration fee refunds must be processed through registration cancellation");
        add("settlement.refund.returnOrderRequired", "已发药处方不能直接退费，须凭药房核收的待退费退药单办理", "A dispensed prescription cannot be refunded directly; a pharmacy-accepted return order is required");
        add("settlement.refund.techNoticeRequired", "未开始执行的医技退费前必须完成后果告知并确认", "Refund notice and confirmation are required before refunding an unexecuted tech order");
        add("settlement.refund.success", "退费成功", "Refund succeeded");
        add("settlement.returnOrder.notFound", "退药单不存在", "Return order not found");
        add("settlement.returnOrder.invalidStatus", "退药单状态不允许退费：{0}", "Return order cannot be refunded in status {0}");
        add("settlement.returnOrder.success", "退药退费成功，处方已退药", "Return refund succeeded; prescription marked returned");
        add("settlement.email.invalid", "邮箱格式不正确", "Invalid email address");
        add("settlement.email.sent", "电子版凭据已模拟发送至 {0}", "Electronic receipt simulated as sent to {0}");
        add("settlement.receipt.none", "该收费单尚未生成凭据", "No receipt generated yet");
        add("settlement.source.notFound", "收费来源单据不存在", "Source document not found");
        add("settlement.source.amountMismatch", "收费单金额与来源单据不一致", "Settlement amount does not match the source document");
        add("settlement.create.invalidCommand", "创建待收费单的参数不完整", "Incomplete request for creating a pending settlement");
        add("settlement.create.invalidItem", "收费明细项的名称、单价或数量不合法", "Invalid charge item name, unit price or quantity");
        add("settlement.create.itemsMismatch", "收费明细合计必须等于应收金额", "The sum of charge items must equal the receivable amount");
        add("settlement.create.sourceMismatch", "来源单据与挂号单不匹配", "The source document does not belong to this registration");
        add("settlement.create.sourceInvalidStatus", "来源单据当前状态不能生成待收费单：{0}", "A pending settlement cannot be created for source status {0}");
        add("settlement.cancel.notPending", "收费单当前状态不能取消：{0}", "Settlement cannot be cancelled in status {0}");
        add("settlement.cancel.alreadyCancelled", "该收费单已取消", "Settlement is already cancelled");
        add("settlement.cancel.sourceNotVoided", "来源单据尚未作废或取消，不能取消待收费单：{0}", "The pending settlement cannot be cancelled because the source document is not voided: {0}");
        add("settlement.cancelled", "收费单已取消", "Settlement cancelled");
        add("settlement.refund.cancelled", "收费单已因来源单据作废而取消，不能退费", "The settlement was cancelled because its source document was voided and cannot be refunded");

        add("techOrder.pay.invalidStatus", "医技申请当前状态不能收费：{0}", "Tech order cannot be paid in status {0}");
        add("techOrder.void.notPrescribingDoctor", "只能作废本人开立的医技申请", "Only the prescribing doctor can void this tech order");
        add("techOrder.void.invalidStatus", "医技申请当前状态不能作废（仅未缴费可作废）：{0}", "Tech order cannot be voided in status {0}; only unpaid orders can be voided");
        add("techOrder.refund.unpaid", "未缴费的医技申请不能退费，可由医生作废", "An unpaid tech order cannot be refunded; the doctor may void it");
        add("techOrder.refund.alreadyRefunded", "该医技申请已退费", "Tech order has already been refunded");
        add("techOrder.refund.voided", "已作废的医技申请不能退费", "A voided tech order cannot be refunded");
        add("techOrder.refund.completed", "已完成的医技申请不能退费", "A completed tech order cannot be refunded");
        add("techOrder.refund.started", "该医技申请已开始执行，不能退费", "Execution has started; this tech order cannot be refunded");
        add("techOrder.refund.invalidStatus", "医技申请当前状态不能退费：{0}", "Tech order cannot be refunded in status {0}");
        add("prescription.pay.invalidStatus", "处方当前状态不能收费：{0}", "Prescription cannot be paid in status {0}");
        add("prescription.void.notPrescribingDoctor", "只能作废本人开立的处方", "Only the prescribing doctor can void this prescription");
        add("prescription.void.invalidStatus", "处方当前状态不能作废（仅未缴费可作废）：{0}", "Prescription cannot be voided in status {0}; only unpaid prescriptions can be voided");
        add("prescription.refund.unpaid", "未缴费的处方不能退费，可由医生作废", "An unpaid prescription cannot be refunded; the doctor may void it");
        add("prescription.refund.alreadyRefunded", "该处方已退费", "Prescription has already been refunded");
        add("prescription.refund.voided", "已作废的处方不能退费", "A voided prescription cannot be refunded");
        add("prescription.refund.dispensedNeedsReturn", "已发药处方不能直接退费，请走退药退费流程", "A dispensed prescription cannot be refunded directly; use the drug return process");
        add("prescription.refund.alreadyReturned", "该处方已退药", "Prescription has already been returned");
        add("prescription.refund.invalidStatus", "处方当前状态不能退费：{0}", "Prescription cannot be refunded in status {0}");
        add("prescription.return.invalidStatus", "处方当前状态不能标记为已退药：{0}", "Prescription cannot be marked returned in status {0}");
        add("returnOrder.refund.invalidStatus", "退药单当前状态不能完成退费：{0}", "Return order cannot complete refund in status {0}");

        add("preference.language.invalid", "语言取值不合法", "Invalid language");
        add("preference.theme.invalid", "主题取值不合法", "Invalid theme");
        add("preference.fontSize.invalid", "字号取值不合法", "Invalid font size");

        add("settlement.paymentMethod.sourceMismatch", "收费单与来源单据的支付方式不一致", "Payment method differs between settlement and source document");
        add("settlement.receipt.notPaid", "收费成功后才能生成电子凭据", "An electronic receipt can only be generated after payment");
        add("schedule.releaseFailed", "号源释放失败：排班余号已满", "Failed to release slot: schedule is already full");

        // ---------- 医技项目字典（tech_item） ----------
        add("tech.item.code_invalid", "医技项目编码格式不合法，应形如 CHECK-CT-CHEST、LAB-CBC 或 TREAT-NEB",
                "Invalid tech item code; expected a format like CHECK-CT-CHEST, LAB-CBC or TREAT-NEB");
        add("tech.item.type_required", "医技项目必须指定类型：CHECK、LAB 或 TREATMENT",
                "Tech item type is required: CHECK, LAB or TREATMENT");
        add("tech.item.department_required", "医技项目必须指定执行科室", "Executing department is required for a tech item");
        add("tech.item.name_zh_invalid", "医技项目中文名称必填且不超过 100 字符",
                "Chinese name is required and must be at most 100 characters");
        add("tech.item.name_en_invalid", "医技项目英文名称必填且不超过 150 字符",
                "English name is required and must be at most 150 characters");
        add("tech.item.name_invalid", "医技项目名称不能包含控制字符", "Tech item name must not contain control characters");
        add("tech.item.price_invalid", "医技项目价格必须是非负金额且最多两位小数",
                "Unit price must be non-negative with at most two decimals");
        add("tech.item.keyword_too_long", "查询关键字不能超过 50 字符", "Keyword must not exceed 50 characters");
        add("tech.item.forbidden", "当前角色无权查看医技项目字典", "Current role cannot read the tech item dictionary");
        add("tech.item.not_found", "所选医技项目不存在：ID={0}", "Tech item not found: id={0}");
        add("tech.item.disabled", "所选医技项目已停用：{0}", "Tech item is disabled: {0}");
        add("tech.item.type_mismatch", "所选项目「{0}」不属于当前医技类型 {1}",
                "Tech item '{0}' does not belong to type {1}");
        add("tech.item.department_missing", "医技项目未绑定执行科室：{0}", "Tech item has no executing department: {0}");

        // ---------- 医技申请（TechOrder / FR-30 / FR-31 / BR-07 / BR-18） ----------
        add("tech.order.created", "已开立 {0} 张医技申请（待缴费）", "Created {0} tech order(s) awaiting payment");
        add("tech.order.voided", "已作废未缴费医技申请", "Unpaid tech order voided");
        add("tech.order.started", "已记录实际开始执行事实", "Execution start recorded");
        add("tech.result.draft_saved", "结果草稿已保存，状态保持待执行", "Result draft saved; order remains waiting for execution");
        add("tech.result.completed", "正式结果已提交并完成", "Formal result submitted and completed");
        add("tech.order.registration_required", "请选择本次就诊的挂号单", "registrationId is required");
        add("tech.order.items_required", "请至少开立一张医技申请并选择项目", "At least one tech order with items is required");
        add("tech.order.too_many", "一次最多开立 {0} 张医技申请", "At most {0} tech orders can be created at once");
        add("tech.order.line_required", "医技申请内容不能为空", "Order line must not be null");
        add("tech.order.type_required", "请选择医技类型（检查/检验/处置）", "techType is required");
        add("tech.order.payment_method_required", "开立需缴费项目前，须先询问患者并选择支付方式",
                "Ask the patient and select a payment method before creating a billable order");
        add("tech.order.too_many_items", "单张申请最多 {0} 个明细", "At most {0} items are allowed per order");
        add("tech.order.mixed_departments", "一张医技申请只能包含同一执行科室的项目，请拆分为多张申请",
                "One tech order may only contain items of the same executing department; split it into multiple orders");
        add("tech.order.item_required", "医技申请明细缺少项目 ID", "Each item line requires techItemId");
        add("tech.order.duplicate_item", "同一张申请中不能重复选择同一医技项目",
                "Duplicate tech item in one order is not allowed");
        add("tech.order.quantity_invalid", "项目数量须为 1～99 的整数", "Quantity must be an integer between 1 and 99");
        add("tech.order.id_required", "医技申请 ID 不能为空", "techOrderId is required");
        add("tech.order.not_found", "医技申请不存在", "Tech order not found");
        add("tech.order.not_treating_doctor", "只能查看或处理本人接诊患者的医技申请",
                "Only the treating doctor may access this registration's tech orders");
        add("tech.order.forbidden", "当前角色无权查看或操作该医技申请", "Current role cannot access this tech order");
        add("tech.role.doctor_only", "仅门诊医生可执行该操作", "Only an outpatient doctor may perform this operation");
        add("tech.role.tech_only", "仅检查/检验/处置医技角色可执行该操作",
                "Only check, lab or treatment clinicians may perform this operation");
        add("tech.role.cashier_only", "仅挂号收费员可执行该操作", "Only the registration cashier may perform this operation");
        add("tech.order.out_of_scope", "越权拒绝：只能处理本科室、本类型的医技申请",
                "Access denied: only orders of your own department and type are allowed");
        add("tech.order.invalid_state", "医技申请当前状态不允许该操作：{0}",
                "Operation is not allowed in the current tech order status: {0}");
        add("tech.order.completed_readonly", "已完成记录只读，不能继续修改、提交或执行",
                "Completed tech orders are read-only");
        add("tech.order.refunded_readonly", "该申请已退费关闭，不能继续执行或提交",
                "This tech order has been refunded and is closed");
        add("tech.order.already_started", "该申请已记录开始执行，无需重复开始", "Execution has already started for this order");
        add("tech.order.not_started", "请先记录“开始执行”，再提交正式结果；仅保存草稿不代表已开始执行",
                "Record execution start before submitting the formal result; saving a draft does not mean execution started");
        add("tech.order.state_changed", "申请状态已发生变化，请刷新后重试", "The order state changed; please refresh and retry");
        add("tech.registration.not_in_consultation", "当前挂号状态不是就诊中（IN_CONSULTATION），只有在就诊中的本人接诊患者可开立或作废医技申请",
                "Only an in-consultation visit of the treating doctor allows creating or voiding tech orders");
        add("tech.registration.not_treating_doctor", "越权拒绝：只能处理本人接诊的诊次",
                "Access denied: only the treating doctor may operate on this visit");
        add("tech.void.not_owner", "只能作废本人开立的医技申请", "Only the prescribing doctor can void this order");
        add("tech.void.not_allowed", "仅尚未缴费的本人申请可作废；已缴费只能由收费员按退费流程办理，当前状态：{0}",
                "Only an unpaid order can be voided by the doctor; paid orders must go through the cashier refund flow. Current status: {0}");
        add("tech.reason.too_long", "原因不能超过 200 字符", "Reason must not exceed 200 characters");
        add("tech.worklist.view_invalid", "view 参数只能是 pending 或 completed", "view must be pending or completed");
        add("tech.logs.forbidden", "当前角色无权查看医技申请留痕", "Current role cannot view tech order logs");

        // ---------- 医技结果模板校验 ----------
        add("tech.result.empty", "结果内容不能为空", "Result content must not be blank");
        add("tech.result.too_long", "结果内容长度不能超过 2000 字符", "Result content must not exceed 2000 characters");
        add("tech.result.html_not_allowed", "结果内容仅支持纯文本，不允许 HTML 标签",
                "Result content must be plain text without HTML tags");
        add("tech.result.format_invalid", "结果格式不符合模板，请使用“字段名：内容”，每行一个字段；模板：{0}",
                "Invalid result format; use 'Label: value' with one field per line; template: {0}");
        add("tech.result.label_invalid", "结果中出现未知字段「{0}」；模板：{1}", "Unknown result field '{0}'; template: {1}");
        add("tech.result.label_duplicate", "结果字段「{0}」重复，请合并为一行", "Duplicate result field '{0}'");
        add("tech.result.field_too_long", "字段「{0}」内容不能超过 {1} 字符", "Field '{0}' must not exceed {1} characters");
        add("tech.result.draft_empty", "请至少填写一项结果草稿内容，例如：{0}", "Fill in at least one result draft field, for example: {0}");
        add("tech.result.required_field_missing", "正式提交缺少必填字段「{0}」", "Required field '{0}' is missing");
        add("tech.result.lab_value_missing", "检验结果的正式提交须包含至少一个检验数值或明确结果词（如数值、阴性、阳性、未见异常）",
                "A formal lab result must contain at least one numeric value or explicit result term (e.g. number, negative, positive, normal)");

        // ---------- 药房药库域（FR-32 发药 / FR-33 入库与调整 / BR-08 退药核收，张鹏飞主责） ----------
        add("pharmacy.prescription.notFound", "处方不存在", "Prescription not found");
        add("pharmacy.dispense.invalidStatus", "只有已缴费且待发药的处方可发药；当前为「{0}」。未缴费处方不得发药",
                "Only a paid prescription awaiting dispensing can be dispensed; current status: {0}. Unpaid prescriptions cannot be dispensed");
        add("pharmacy.dispense.settlementNotPaid", "对应处方收费单不是已收费状态，禁止发药",
                "The prescription settlement is not paid; dispensing is not allowed");
        add("pharmacy.dispense.noItems", "处方没有药品明细，不能发药", "The prescription has no drug items and cannot be dispensed");
        add("pharmacy.dispense.drugDisabled", "药品缺失或已停用：{0}", "Drug is missing or disabled: {0}");
        add("pharmacy.dispense.stockShortage", "库存不足，未发药、未扣减任何库存：{0}",
                "Insufficient stock; nothing was dispensed or deducted: {0}");
        add("pharmacy.dispense.concurrent", "库存已被其他操作更新，请刷新后重试", "Stock was updated by another operation; please refresh and retry");
        add("pharmacy.dispensed", "发药成功，库存已扣减", "Dispensed successfully; stock deducted");
        add("pharmacy.return.invalidStatus", "只有已发药处方可办理退药核收；当前为「{0}」",
                "Only a dispensed prescription can be accepted for return; current status: {0}");
        add("pharmacy.return.pendingExists", "该处方已有待退费退药单，不能重复生成",
                "This prescription already has a return order awaiting refund");
        add("pharmacy.return.completedExists", "该处方已退药完成，不能重复核收",
                "This prescription has already been returned and cannot be accepted again");
        add("pharmacy.return.reasonRequired", "请填写退药核收原因", "A return acceptance reason is required");
        add("pharmacy.return.reasonTooLong", "退药核收原因不能超过 200 字符", "The return acceptance reason must not exceed 200 characters");
        add("pharmacy.return.dispenseMissing", "未找到原发药记录，不能核收退药", "The original dispensing record was not found; cannot accept the return");
        add("pharmacy.return.settlementNotPaid", "未找到原已收费处方收费单，不能核收退药",
                "No paid settlement was found for this prescription; cannot accept the return");
        add("pharmacy.return.noItems", "处方没有药品明细，不能核收退药", "The prescription has no drug items; cannot accept the return");
        add("pharmacy.return.accepted", "退药核收成功，库存已回补，退药单待收费员退费",
                "Returned medicines accepted; stock restored and the return order is awaiting cashier refund");
        add("pharmacy.returnOrder.notFound", "退药单不存在", "Return order not found");
        add("pharmacy.status.invalid", "状态筛选值不合法：{0}", "Invalid status filter: {0}");
        add("pharmacy.keyword.tooLong", "查询关键字不能超过 50 字符", "Keyword must not exceed 50 characters");
        add("pharmacy.drug.notFound", "药品不存在", "Drug not found");
        add("pharmacy.stock.quantityInvalid", "入库数量须为 1～99999 的正整数", "Inbound quantity must be an integer between 1 and 99999");
        add("pharmacy.stock.inboundReasonRequired", "请填写入库原因/来源", "An inbound reason or source is required");
        add("pharmacy.stock.adjustReasonRequired", "库存调整必须填写原因", "A reason is required for stock adjustment");
        add("pharmacy.stock.reasonTooLong", "原因不能超过 200 字符", "Reason must not exceed 200 characters");
        add("pharmacy.stock.deltaInvalid", "调整数量须为非零整数（盘盈为正、盘亏为负）",
                "Adjustment quantity must be a non-zero integer (positive for surplus, negative for shortage)");
        add("pharmacy.stock.adjustNegative", "调整失败：调整后库存为 {0}，库存不得为负（拒绝整笔调整）",
                "Adjustment rejected: resulting stock would be {0}; stock must not be negative");
        add("pharmacy.stock.concurrent", "库存已被其他操作更新，请刷新后重试", "Stock was updated by another operation; please refresh and retry");
        add("pharmacy.stock.inboundSuccess", "入库成功，库存已增加", "Inbound recorded; stock increased");
        add("pharmacy.stock.adjustSuccess", "库存调整成功", "Stock adjusted successfully");
        add("pharmacy.flow.typeInvalid", "流水类型不合法：{0}", "Invalid stock flow type: {0}");
        add("pharmacy.catalog.forbidden", "AP-01 已确认仅药房管理员可维护药品目录",
                "AP-01 is confirmed: only the pharmacist may maintain the drug catalog");
        add("pharmacy.catalog.codeRequired", "请填写药品编码", "Drug code is required");
        add("pharmacy.catalog.codeTooLong", "药品编码不能超过 {0} 字符", "Drug code must not exceed {0} characters");
        add("pharmacy.catalog.codeDuplicate", "药品编码已存在（uk_drug_code）：{0}", "Drug code already exists (uk_drug_code): {0}");
        add("pharmacy.catalog.codeImmutable", "药品编码不可修改", "Drug code is immutable");
        add("pharmacy.catalog.nameZhRequired", "请填写药品中文名", "Chinese drug name is required");
        add("pharmacy.catalog.nameZhTooLong", "药品中文名不能超过 {0} 字符", "Chinese drug name must not exceed {0} characters");
        add("pharmacy.catalog.nameEnTooLong", "药品英文名不能超过 {0} 字符", "English drug name must not exceed {0} characters");
        add("pharmacy.catalog.specRequired", "请填写药品规格", "Drug specification is required");
        add("pharmacy.catalog.specTooLong", "药品规格不能超过 {0} 字符", "Drug specification must not exceed {0} characters");
        add("pharmacy.catalog.unitRequired", "请填写药品单位", "Drug unit is required");
        add("pharmacy.catalog.unitTooLong", "药品单位不能超过 {0} 字符", "Drug unit must not exceed {0} characters");
        add("pharmacy.catalog.priceInvalid", "药品单价须为非负数字（最多两位小数）", "Unit price must be a non-negative number with at most 2 decimals");
        add("pharmacy.catalog.priceScaleInvalid", "药品单价最多保留两位小数", "Unit price may have at most 2 decimal places");
        add("pharmacy.catalog.disableWithStock", "该药品当前库存为 {0}，不能停用（须先清空库存）",
                "Drug still has stock {0}; it cannot be disabled until stock is cleared");
        add("pharmacy.catalog.createSuccess", "药品目录新增成功（初始库存 0，不改动库存流水）",
                "Drug catalog entry created (initial stock 0; no stock flow written)");
        add("pharmacy.catalog.updateSuccess", "药品目录维护成功（不改库存与历史价格快照）",
                "Drug catalog updated (stock and historical price snapshots unchanged)");

        // ---------- P1 受控 AI 就医问答（FR-34） ----------
        add("ai.rate_limited", "提问过于频繁，请稍后再试（每分钟最多 {0} 次）",
                "Too many questions; please try again later (at most {0} per minute)");
        add("ai.question.empty", "请输入你想咨询的系统操作或就医流程问题（1～{0} 个字符）",
                "Please enter a question about system operations or care processes (1-{0} characters)");
        add("ai.question.too_long", "问题长度不能超过 {0} 个字符", "Question must not exceed {0} characters");

        // ---------- 范天辰门诊医生/处方域：新团队基线上追加的缺失服务端消息 ----------
        add("outpatient.doctor.required", "仅门诊医生可执行该操作", "Only outpatient doctors can perform this action");
        add("outpatient.visit.notOwned", "只能处理本人排班并接诊的患者", "You can only handle patients assigned to your own schedule and accepted by you");
        add("outpatient.visit.notInConsultation", "当前就诊状态不允许该操作：{0}", "This action is not allowed in the current visit status: {0}");
        add("outpatient.visit.concurrentChange", "病历已被更新，请刷新后重试", "The medical record has already changed. Refresh and try again");
        add("outpatient.accept.success", "接诊成功，已进入就诊中", "Patient accepted; consultation started");
        add("outpatient.complete.success", "本次就诊已完成", "The consultation has been completed");
        add("medicalRecord.empty", "请至少填写一项病历内容", "Enter at least one section of the medical record");
        add("medicalRecord.fieldTooLong", "病历内容超过允许长度，请精简后保存", "The medical record content is too long; shorten it and save again");
        add("medicalRecord.readOnly", "本次就诊已完成，病历只读", "The medical record is read-only because this consultation is complete");
        add("medicalRecord.saved", "病历已保存", "Medical record saved");
        add("prescription.notFound", "处方不存在", "Prescription not found");
        add("prescription.create.invalidCommand", "开方请求不完整，请检查后重试", "The prescription request is incomplete; check it and try again");
        add("prescription.items.empty", "每张处方至少需要一种药品", "Each prescription must contain at least one medication");
        add("prescription.item.invalid", "处方明细缺少药品，请重新选择", "A prescription item is missing a medication; select it again");
        add("prescription.quantity.invalid", "药品数量必须为正整数", "Medication quantity must be a positive whole number");
        add("prescription.days.invalid", "用药天数必须为正整数", "Days of medication must be a positive whole number");
        add("prescription.usage.required", "请完整填写用法、用量和频次", "Enter the route of administration, dosage, and frequency");
        add("prescription.usage.tooLong", "用法、用量或频次超过允许长度，请精简后重试", "The route, dosage, or frequency is too long; shorten it and try again");
        add("prescription.drug.unavailable", "所选药品不存在或已停用，请重新选择", "The selected medication does not exist or is disabled; choose another");
        add("prescription.amount.outOfRange", "处方金额超出系统可处理范围", "The prescription total exceeds the supported amount range");
        add("prescription.paymentMethod.required", "请先询问患者，为每张处方选择支付方式", "Ask the patient and select a payment method for each prescription");
        add("prescription.paymentMethod.unsupported", "所选支付方式当前不可用，请重新选择", "The selected payment method is not available. Please choose again");
        add("prescription.created", "处方已开立，当前为待缴费；请按现场流程缴费", "Prescription created and awaiting payment; follow the on-site payment procedure");
        add("prescription.void.success", "未缴费处方已作废，对应的待收费单已取消", "The unpaid prescription and its pending settlement have been cancelled");
        add("prescription.void.visitNotInConsultation", "仅在本诊次就诊中可作废未缴费处方：{0}", "Unpaid prescriptions can only be voided during the active consultation: {0}");

        // ---------- P1-A：模拟外设、医保卡演示授权、模拟短信与退费进度 ----------
        add("demo.idCard.success", "身份证模拟读卡成功（固定教学数据，未连接真实读卡器）", "Simulated ID card read succeeded (fixed teaching data; no physical reader)");
        add("demo.medicalCard.readSuccess", "医保卡模拟读卡成功，演示授权120秒内有效且仅可使用一次", "Simulated medical card read succeeded. The demo authorization is valid for 120 seconds and can be used once");
        add("demo.medicalCard.readFailed", "医保卡模拟读卡失败，未生成支付授权，未发生收费；请重试成功后再收费", "Simulated medical card read failed. No payment authorization was issued and no charge occurred; retry successfully before payment");
        add("demo.medicalCard.invalidScenario", "模拟读卡场景不合法，仅支持SUCCESS或FAILURE", "Invalid simulated card-read scenario; only SUCCESS or FAILURE is supported");
        add("settlement.medicalCard.verificationRequired", "医保卡（演示）须先完成当前收费员的成功模拟读卡；授权缺失、已使用或无效，未发生收费", "The medical insurance card (demo) requires a successful simulated read by this cashier. Authorization is missing, already used or invalid; no charge occurred");
        add("settlement.medicalCard.expired", "医保卡模拟读卡授权已过期，未发生收费；请重新模拟读卡", "The simulated medical card authorization expired; no charge occurred. Read the demo card again");
        add("settlement.medicalCard.notOwner", "该医保卡模拟读卡授权不属于当前收费员；未发生收费，请本人重新模拟读卡", "This simulated medical card authorization belongs to another cashier; no charge occurred. Read the demo card again yourself");
        add("refund.progress.notRefunded", "该收费单尚未完成退费，暂无退款进度", "This settlement has not been refunded; no refund progress is available");
        add("refund.exception.reported", "已提交退费异常复核（模拟队列），请等待收费员处理", "Refund exception submitted to the simulated review queue");
        add("refund.exception.alreadyArrived", "该退费已模拟到账，不能再报告未到账异常", "The simulated refund has already arrived; an arrival exception cannot be reported");
        add("refund.exception.alreadyOpen", "该退费已有待处理的异常复核，请勿重复提交", "An exception review is already open for this refund");
        add("refund.exception.reasonRequired", "请填写退费异常的具体情况", "Describe the refund exception");
        add("refund.exception.reasonTooLong", "退费异常说明不能超过200字符", "The refund exception description must be at most 200 characters");
        add("refund.review.resultInvalid", "复核结果取值不合法，仅支持CONFIRMED_ARRIVED或KEEP_PROCESSING", "Invalid review result; use CONFIRMED_ARRIVED or KEEP_PROCESSING");
        add("refund.review.noteRequired", "人工复核必须填写处理说明", "A manual review note is required");
        add("refund.review.noteTooLong", "复核处理说明不能超过200字符", "The review note must be at most 200 characters");
        add("refund.review.notFound", "退费异常复核记录不存在", "Refund exception review record not found");
        add("refund.review.alreadyHandled", "该退费异常已由工作人员处理，请刷新查看", "This refund exception has already been handled; refresh to view it");
        add("refund.review.resolved", "退费异常复核已处理（模拟）", "Refund exception review resolved (simulated)");
        add("refund.arrival.openException", "该退费存在待处理异常复核，请先在复核队列处理", "This refund has an open exception review; resolve it in the review queue first");
        add("refund.arrival.alreadyArrived", "该退费已标记模拟到账，不能重复操作", "This simulated refund has already arrived");
        add("refund.arrival.simulated", "已标记模拟到账并记录模拟短信（不发生真实资金变动）", "Marked as simulated as arrived and recorded a simulated SMS (no real funds moved)");

        // ---------- P1-B教学候选：取号签到、同日冲突、信誉、替诊 ----------
        add("p1b.attendance.actionInvalid", "到院动作只能是 PICKUP（取号）或 CHECKIN（签到）", "Attendance action must be PICKUP or CHECKIN");
        add("p1b.attendance.statusInvalid", "当前挂号状态不能取号或签到（需到院确认/现场缴费后的待诊状态）：{0}", "Pickup/check-in requires WAIT_CONSULTATION after arrival/payment; current status: {0}");
        add("p1b.attendance.notToday", "取号和签到仅限预约就诊当天办理", "Pickup and check-in are only available on the appointment date");
        add("p1b.attendance.alreadyRecorded", "该挂号单已完成 {0}，不能重复记录", "This registration already has {0} recorded");
        add("p1b.patient.notOwned", "只能为本人账号名下的实际就诊人操作", "You may only act for a patient owned by your account");
        add("p1b.credit.restricted", "信誉分 {0} 低于限制阈值 {1}，公众线上预约受限至 {2}；可到窗口咨询或完成就诊恢复信誉（教学规则）", "Credit {0} is below the threshold {1}; online booking is restricted until {2}. Visit the counter or complete visits to recover (teaching rule)");
        add("p1b.duplicate.confirmRequired", "该实际就诊人同日已有有效挂号，请先查看重复挂号/爽约提示并确认是否继续", "This patient already has an active same-day registration; review the duplicate/no-show warning and confirm before continuing");
        add("p1b.replacement.required", "替诊登记必须选择原挂号单、更高等级替诊排班并填写非患者原因", "Choose an original registration, a higher-level replacement schedule and a non-patient reason");
        add("p1b.replacement.reasonTooLong", "替诊原因不能超过280字", "Replacement reason must be at most 280 characters");
        add("p1b.replacement.noteTooLong", "人工跟进记录不能超过450字", "Follow-up note must be at most 450 characters");
        add("p1b.replacement.statusInvalid", "当前挂号状态不能发起替诊：{0}", "Replacement cannot be initiated in registration status {0}");
        add("p1b.replacement.exists", "该挂号单已有替诊告知，不能重复发起", "A replacement offer already exists for this registration");
        add("p1b.replacement.scheduleUnavailable", "所选替诊排班已停诊、日期已过或号源不足", "The proposed replacement schedule is disabled, past or has no slots");
        add("p1b.replacement.notHigherLevel", "替诊医生的等级必须严格高于原预约医生", "The replacement doctor's level must be strictly higher than the original doctor");
        add("p1b.replacement.crossHospital", "替诊排班必须与原挂号属于同一家医院且科室、医生处于启用状态", "The replacement schedule must belong to the same hospital as the original registration, with enabled department and doctor");
        add("p1b.replacement.notOwned", "只能处理本账号名下患者的替诊告知", "You may only handle replacement offers for patients owned by your account");
        add("p1b.replacement.alreadyResponded", "该替诊告知已经选择，不能重复接受或拒绝", "This replacement offer already has a response");
        add("p1b.replacement.followUpRequired", "请填人工跟进处理记录后再关闭", "Enter a manual follow-up note before closing");
        add("p1b.replacement.notFound", "替诊告知单不存在", "Replacement offer not found");
        add("p1b.replacement.followUpNotOpen", "只有患者已拒绝且等待人工跟进的替诊单可以登记处理", "Only rejected offers awaiting manual follow-up can be closed");
        add("tech.item.admin.forbidden", "当前仅为ROOT开放医技项目教学维护，其余角色只读", "Tech-item teaching maintenance is ROOT-only; other roles are read-only");
        add("tech.item.admin.departmentMismatch", "执行科室不存在、已停用或不匹配项目类型（检查/检验/处置须选择对应科室）", "Executing department is missing, disabled or does not match the item type");
        add("tech.item.admin.codeExists", "医技项目编码已存在：{0}", "A tech item with this code already exists: {0}");
        add("tech.item.admin.created", "医技项目已创建并写入审计日志", "Tech item created and audit-logged");
        add("tech.item.admin.updated", "医技项目已更新；历史业务单价快照不回写", "Tech item updated; historical price snapshots remain unchanged");
        add("tech.item.codeTypeMismatch", "项目编码前缀必须匹配项目类型：{0}", "Item code prefix must match its type: {0}");
        add("schedule.admin.required", "请填写必填的排班信息", "Required schedule fields are missing");
        add("schedule.admin.createActiveOnly", "新开排班必须为启用状态；历史停诊排班请使用复诊", "A new schedule must be active; reopen an existing closed schedule instead");
        add("schedule.admin.dateRequired", "日期格式无效，请使用 yyyy-MM-dd", "Invalid date; use yyyy-MM-dd");
        add("schedule.admin.pastReadOnly", "历史日期排班只读，不能新开、调号或启停", "Past-date schedules are read-only and cannot be created, resized, closed or reopened");
        add("schedule.admin.periodInvalid", "时段只能是上午AM或下午PM", "Period must be AM or PM");
        add("schedule.admin.slotsRange", "总号源须为1到200的整数", "Total slots must be an integer from 1 to 200");
        add("schedule.admin.feeInvalid", "挂号费须为非负且最多两位小数、金额不超过99999999.99", "Fee must be non-negative, at most two decimals and no more than 99999999.99");
        add("schedule.admin.doctorInvalid", "请选择已启用且角色为门诊医生的员工", "Select an enabled outpatient doctor");
        add("schedule.admin.departmentInvalid", "请选择已启用的科室", "Select an enabled department");
        add("schedule.admin.doctorDepartmentMismatch", "排班科室必须与医生所属科室一致", "Schedule department must match the doctor's department");
        add("schedule.admin.slotExists", "该医生当日上午/下午已有排班；请调整或重新启用已有排班，不能重复新建", "This doctor already has a schedule for that date and period; adjust or reopen it instead");
        add("schedule.admin.notFound", "排班不存在", "Schedule not found");
        add("schedule.admin.dateRangeInvalid", "开始日期不能晚于结束日期", "Start date cannot be after end date");
        add("schedule.admin.statusInvalid", "状态筛选仅支持ALL、ENABLED、DISABLED", "Status filter must be ALL, ENABLED or DISABLED");
        add("schedule.admin.belowUsed", "总号源不能小于已占用的号数（含待就诊有效挂号）：{0}", "Total slots cannot be below the number already used: {0}");
        add("schedule.admin.noChange", "提交的值与当前值相同，无需调整", "The submitted value already matches the current value");
        add("schedule.admin.closeReasonRequired", "停诊必须填写原因", "A reason is required to close a schedule");
        add("schedule.admin.reasonTooLong", "原因最多200字", "Reason must be at most 200 characters");
        add("schedule.admin.created", "排班已创建并写入审计日志", "Schedule created and audit-logged");
        add("schedule.admin.slotsUpdated", "排班号源已调整并写入审计日志", "Schedule slots updated and audit-logged");
        add("schedule.admin.statusUpdated", "排班状态已更新并写入审计日志", "Schedule status updated and audit-logged");
        add("aftercare.visit.notFound", "未找到可查看的已完成就诊记录", "No completed visit record is available to view");
        add("priority.patient.required", "请选择要申请优待政策的实际就诊人", "Select the patient for the priority-policy application");
        add("priority.policy.invalid", "优待政策类型无效，请刷新后重新选择", "Invalid priority policy type; refresh and choose again");
        add("priority.confirm.required", "请先确认本人声明和教学模拟说明", "Confirm the self-declaration and teaching-simulation notice first");
        add("priority.statement.invalid", "请填写至少4个字、最多300字的模拟申请说明", "Enter a simulated application statement of 4 to 300 characters");
        add("priority.patient.notFound", "未找到当前账号名下可申请的实际就诊人", "No patient owned by the current account is available for this application");
        add("priority.alreadySelected", "该实际就诊人已选择此优待类型；如需变更请申请其他类型或先撤回", "This patient already has this priority type; apply for another type or withdraw first");
        add("priority.stateChanged", "优待选择状态已变化，请刷新后重试", "The priority selection changed; refresh and try again");
        add("priority.application.notFound", "未找到可撤回的本人优待申请", "No priority application owned by the current account is available to withdraw");
        add("priority.application.notActive", "该优待申请已不是当前生效类型，无法撤回", "This priority application is no longer active and cannot be withdrawn");
        add("priority.autoApproved", "模拟申请已提交并立即自动通过，已设为当前优待类型", "Simulated application submitted and immediately auto-approved as the current priority type");
        add("priority.withdrawn", "当前优待类型已撤回，历史记录保留", "Current priority type withdrawn; history is retained");
        add("prescription.review.notApproved", "该处方尚未通过药师审方，不能收费或发药", "This prescription has not been approved by a pharmacist and cannot be paid or dispensed");
        add("review.status.invalid", "审方状态筛选仅支持PENDING/APPROVED/RETURNED/CANCELLED", "Review status must be PENDING, APPROVED, RETURNED or CANCELLED");
        add("review.notFound", "未找到可查看的审方记录", "Prescription review not found");
        add("review.decision.invalid", "审方决定只能是APPROVE或RETURN", "Review decision must be APPROVE or RETURN");
        add("review.comment.tooLong", "审方意见最多500字", "Review comment must not exceed 500 characters");
        add("review.return.commentRequired", "退回处方必须填写审方意见", "A comment is required when returning a prescription");
        add("review.alreadyDecided", "该审方版本已处理，不能重复决定", "This review version has already been decided");
        add("review.prescription.notReviewable", "处方当前状态不可审方或重提", "The prescription cannot be reviewed or resubmitted in its current state");
        add("review.items.missing", "处方没有可审方明细", "The prescription has no items to review");
        add("review.doctor.required", "只有开单门诊医生可以重审退回的处方", "Only the prescribing outpatient doctor can resubmit a returned prescription");
        add("review.prescription.notOwned", "只能处理本人开立的处方", "Only the doctor who prescribed it can process this prescription");
        add("review.resubmit.returnedOnly", "只有最近版本为已退回的处方可以重新提交审方", "Only a prescription whose latest review was returned can be resubmitted");
        add("review.resubmit.responseRequired", "重新提交审方必须填写至少2个字的医生回应", "Enter a doctor response of at least 2 characters when resubmitting for review");
        add("review.guidance.exists", "该处方已有用药指导快照，不能重复生成", "Medication guidance already exists for this prescription");
        add("review.pharmacist.required", "只有药房管理员（药师）可以审方", "Only a pharmacist can review prescriptions");
        add("review.decided", "审方决定已保存", "Review decision saved");
        add("review.resubmitted", "处方已重新提交药师审方", "Prescription resubmitted for pharmacist review");
        add("summary.doctorOnly", "只有门诊医生可以维护患者版小结", "Only outpatient doctors can manage patient visit summaries");
        add("summary.notFound", "未找到小结或就诊诊次", "Visit summary or visit not found");
        add("summary.notOwned", "只能维护本人接诊的诊次小结", "Only the treating doctor can manage this visit summary");
        add("summary.visit.notCompleted", "只有已完成的本人诊次可以创建患者版小结", "A patient summary can only be created for the doctor's completed visit");
        add("summary.draft.exists", "该诊次已有草稿，请继续编辑现有草稿", "A draft already exists for this visit; edit the existing draft");
        add("summary.published.exists", "该诊次已发布，修订请使用新版本入口", "This visit already has a published summary; use revision to create a new version");
        add("summary.notDraft", "只有草稿可以编辑或发布", "Only a draft summary can be edited or published");
        add("summary.stateChanged", "小结状态已变化，请刷新后重试", "Summary state changed; refresh and try again");
        add("summary.revision.noPublished", "尚未发布过的小结不能发起修订", "A revision requires an already published summary");
        add("summary.content.required", "小结内容不完整", "Summary content is incomplete");
        add("summary.title.invalid", "小结标题不能为空且不超过200字", "Summary title is required and must not exceed 200 characters");
        add("summary.text.invalid", "病情摘要不能为空且不超过2000字", "Summary text is required and must not exceed 2000 characters");
        add("summary.advice.invalid", "康复与注意事项不能为空且不超过2000字", "Advice is required and must not exceed 2000 characters");
        add("summary.followup.invalid", "复诊提示最多500字", "Follow-up note must not exceed 500 characters");
        add("summary.draft.saved", "患者版小结草稿已保存，尚未对患者发布", "Patient summary draft saved; not yet released to the patient");
        add("summary.published", "患者版小结已发布并冻结；患者可见最新已发布版本", "Patient summary published and frozen; the latest published version is visible to the patient");
        add("summary.revision.created", "已从已发布版本创建新草稿，原发布版本仍对患者可见", "New draft created from the published summary; the old version remains visible until republished");
        add("report.authorOnly", "只有检查/检验/处置医生可以新建并提交报告", "Only examination/laboratory/treatment doctors can author and submit reports");
        add("report.doctorOnly", "只有开单门诊医生可以审核报告、确认异常", "Only the ordering outpatient doctor can review reports and acknowledge alerts");
        add("report.order.notFound", "未找到可操作的已完成医技单", "The completed technical order is not available");
        add("report.order.notCompleted", "只有已完成执行的医技单才能创建患者报告", "Only completed technical orders can have a patient report");
        add("report.scope.forbidden", "无权操作该医技报告", "You are not allowed to access this report");
        add("report.notFound", "报告不存在或无权查看", "Report not found or not accessible");
        add("report.activeExists", "该医技单已有草稿或待审核报告，请继续处理当前版本", "This order already has a draft or submitted report; continue that version");
        add("report.alertPending", "上一版危急报告尚未由开单医生确认处置，不能新建修订版本", "The previous critical report is awaiting acknowledgement; a new revision is not allowed yet");
        add("report.content.invalid", "报告内容不完整", "Report content is incomplete");
        add("report.title.invalid", "报告标题不能为空且不能超过200字", "Report title is required and must not exceed 200 characters");
        add("report.findings.invalid", "检查所见/结果描述不能为空且不能超过2000字", "Findings are required and must not exceed 2000 characters");
        add("report.conclusion.invalid", "报告结论/诊断意见不能为空且不能超过2000字", "Conclusion is required and must not exceed 2000 characters");
        add("report.rows.invalid", "结构化结果须为1到30项，项目名/结果/异常标记须有效", "Provide 1 to 30 structured rows with valid names, results and abnormal flags");
        add("report.notDraft", "只有草稿状态可以修改或提交", "Only draft reports can be edited or submitted");
        add("report.notSubmitted", "只有待审核报告可以进行审核", "Only submitted reports can be reviewed");
        add("report.stateChanged", "报告状态已变化，请刷新后重试", "Report state changed; refresh and try again");
        add("report.decision.invalid", "审核决定只能是APPROVE或RETURN", "Review decision must be APPROVE or RETURN");
        add("report.comment.tooLong", "审核意见最多500字", "Review comment must not exceed 500 characters");
        add("report.return.commentRequired", "退回报告必须填写审核意见", "A comment is required when returning a report");
        add("report.doctor.notOwner", "只有该医技单的开单医生可以审核", "Only the ordering doctor for this technical order can review it");
        add("report.alert.notFound", "异常提醒不存在或不属于当前开单医生", "Alert not found or not owned by the current ordering doctor");
        add("report.alert.alreadyAcknowledged", "该异常已经确认处置，不能重复确认", "This alert has already been acknowledged");
        add("report.alert.dispositionRequired", "确认异常必须填写处置说明且不超过500字", "A disposition of up to 500 characters is required");
        add("report.alert.statusInvalid", "异常提醒状态筛选只支持PENDING、ACKNOWLEDGED", "Alert status filter must be PENDING or ACKNOWLEDGED");
        add("report.created", "报告草稿已创建", "Report draft created");
        add("report.draftSaved", "报告草稿已保存", "Report draft saved");
        add("report.submitted", "报告已提交审核，提交后不可修改", "Report submitted for review and locked");
        add("report.published", "报告审核通过并发布", "Report approved and published");
        add("report.returned", "报告已退回，需新建版本修订", "Report returned; create a new version to revise");
        add("report.alert.acknowledged", "异常已确认处置并留痕", "Alert acknowledged and recorded");
    }

    private static void add(String key, String zh, String en) {
        MESSAGES.put(key, new String[]{zh, en});
    }

    public String resolve(String key, Object... args) {
        String[] pair = MESSAGES.get(key);
        String pattern;
        if (pair == null) {
            pattern = key;
        } else {
            pattern = LanguageContext.isEnglish() ? pair[1] : pair[0];
        }
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                pattern = pattern.replace("{" + i + "}", args[i] == null ? "" : String.valueOf(args[i]));
            }
        }
        return pattern;
    }
}
