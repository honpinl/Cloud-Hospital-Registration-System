package com.neusoft.his.support;

import java.util.List;

public record PageResult<T>(List<T> list, long totalCount) {
}
