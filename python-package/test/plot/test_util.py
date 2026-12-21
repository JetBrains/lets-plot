#
# Copyright (c) 2019. JetBrains s.r.o.
# Use of this source code is governed by the MIT license that can be found in the LICENSE file.
#
import pytest

from lets_plot.plot import util


@pytest.mark.parametrize('val,default,expected', [
    (True, False, True),
    (None, True, True),
    ([1], False, True),
    ('True', False, True),
    ('A', False, True),
    (object(), False, True),
    ('false', False, True),
    (False, True, False),
    (None, False, False),
    ([], True, False),
    ('False', True, False),
    (None, None, None),
    (True, None, True),
])
def test_as_boolean(val, default, expected):
    assert util.as_boolean(val, default=default) == expected


def test_import():
    import lets_plot
    assert lets_plot.__version__ is not None


@pytest.mark.parametrize('columns', [[0, 1], [0, 'y']])
def test_key_int2str_preserves_input_columns(columns):
    pd = pytest.importorskip('pandas')
    data = pd.DataFrame([[1, 2]], columns=columns)

    result = util.key_int2str(data)

    assert list(data.columns) == columns
    assert list(result.columns) == [str(col) for col in columns]
    assert result['0'].tolist() == [1]
