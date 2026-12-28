package com.neusoft.his.common;

import java.util.ArrayList;
import java.util.List;

/**
 * 统一响应对象。真实字段只有 list、totalCount、msg、status 四个；
 * 不新增 code/message/data，也不提供 success() 静态方法。
 * status 约定：200 成功；400 业务拒绝；401 未登录；403 越权；409 并发/重复提交；500 系统异常。
 */
public class RestBean<T> {

    private List<T> list;
    private long totalCount;
    private String msg;
    private int status;

    public RestBean() {
        this.list = new ArrayList<>();
        this.totalCount = 0L;
        this.msg = "";
        this.status = 200;
    }

    public RestBean(List<T> list, long totalCount, String msg, int status) {
        this.list = list == null ? new ArrayList<>() : list;
        this.totalCount = totalCount;
        this.msg = msg == null ? "" : msg;
        this.status = status;
    }

    public static <T> RestBean<T> ok(T item, String msg) {
        List<T> list = new ArrayList<>();
        if (item != null) {
            list.add(item);
        }
        return new RestBean<>(list, list.size(), msg, 200);
    }

    public static <T> RestBean<T> ok(List<T> list, String msg) {
        List<T> safe = list == null ? new ArrayList<>() : list;
        return new RestBean<>(safe, safe.size(), msg, 200);
    }

    public static <T> RestBean<T> okPage(List<T> list, long totalCount, String msg) {
        return new RestBean<>(list, totalCount, msg, 200);
    }

    public static <T> RestBean<T> fail(int status, String msg) {
        return new RestBean<>(new ArrayList<>(), 0L, msg, status);
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list == null ? new ArrayList<>() : list;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(long totalCount) {
        this.totalCount = totalCount;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg == null ? "" : msg;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }
}
