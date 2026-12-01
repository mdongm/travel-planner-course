package com.travel.common;

import java.util.List;

/**
 * 分页结果。列表接口统一返回这个结构：
 * { page: 1, size: 10, total: 35, list: [...] }
 */
public class Page<T> {

    private int page;
    private int size;
    private long total;
    private List<T> list;

    public Page() {
    }

    public Page(int page, int size, long total, List<T> list) {
        this.page = page;
        this.size = size;
        this.total = total;
        this.list = list;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list;
    }
}
