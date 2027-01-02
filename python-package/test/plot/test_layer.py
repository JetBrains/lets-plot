#
# Copyright (c) 2027. JetBrains s.r.o.
# Use of this source code is governed by the MIT license that can be found in the LICENSE file.
#
import pytest

import lets_plot as gg


def test_layer_fixed_aesthetics_with_inherited_mapping():
    plot = gg.ggplot({'x': [0], 'y': [0]}, gg.aes('x', 'y'))
    spec = (plot + gg.layer('point', size=20, color='red')).as_dict()

    assert spec['mapping'] == {'x': 'x', 'y': 'y'}
    assert spec['layers'] == [{'geom': 'point', 'size': 20, 'color': 'red'}]


def test_layer_without_extra_arguments():
    assert gg.layer('point').as_dict() == {'geom': 'point'}


def test_layer_positional_arguments_and_stat_options():
    data = {'v': [1, 2]}
    layer = gg.layer('histogram', 'bin', data, gg.aes('v'), 'identity',
                     bins=10, alpha=0, fill=None, inherit_aes=False)

    assert layer.as_dict() == {
        'geom': 'histogram', 'stat': 'bin', 'data': data, 'mapping': {'x': 'v'},
        'position': 'identity', 'bins': 10, 'alpha': 0, 'inherit_aes': False
    }


@pytest.mark.parametrize('variables', [['x', 'y'], ('x', 'y')])
def test_layer_tooltip_variables(variables):
    spec = gg.layer('point', tooltips=variables).as_dict()
    assert spec['tooltips'] == gg.layer_tooltips(variables).as_dict()


def test_layer_preserves_dataframe_column_names():
    pd = pytest.importorskip('pandas')
    data = pd.DataFrame({0: [1], 1: [2]})
    gg.layer('point', data=data, color='red')
    assert list(data.columns) == [0, 1]
