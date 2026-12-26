#  Copyright (c) 2026. JetBrains s.r.o.
#  Use of this source code is governed by the MIT license that can be found in the LICENSE file.

import pytest

from lets_plot._type_utils import standardize_dict


@pytest.mark.parametrize('values', [range(10), range(0), range(7, 0, -2)])
def test_standardize_range_like_list(values):
    data = standardize_dict({'c': list(values), 'x': values, 'y': values})

    assert data['x'] == data['y'] == data['c']
    assert all(isinstance(value, float) for value in data['x'])
