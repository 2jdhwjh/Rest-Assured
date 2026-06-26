package com.test.platform.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页视图
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "分页结果")
public class PageVO<T> {

    @Schema(description = "总记录数", example = "100")
    private long total;

    @Schema(description = "当前页码", example = "1")
    private long pageNum;

    @Schema(description = "每页大小", example = "10")
    private long pageSize;

    @Schema(description = "数据列表")
    private List<T> records;

    public static <T> PageVO<T> of(com.baomidou.mybatisplus.core.metadata.IPage<T> page) {
        return new PageVO<>(page.getTotal(), page.getCurrent(), page.getSize(), page.getRecords());
    }
}